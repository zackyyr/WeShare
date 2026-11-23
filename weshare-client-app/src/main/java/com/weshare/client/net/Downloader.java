package com.weshare.client.net;

import com.google.gson.JsonObject;
import com.weshare.common.protocol.Protocol;
import com.weshare.common.util.Checksums;

import java.io.*;
import java.nio.file.*;

/**
 * Downloads (or resumes) one file. Each call opens its own connection, so several files can be
 * transferred at once and a dropped connection simply means "call again".
 * <p>
 * Resume rule (FR7.2): the offset is always the size of {@code <name>.part} read from disk right now.
 */
public final class Downloader {
    public interface Listener {
        /** @param done absolute bytes now on disk (includes the resumed part), so the bar starts pre-filled. */
        void onProgress(long done, long total, double bytesPerSecond);

        default void onStatus(String message) {}
    }

    private Downloader() {}

    /** @return the completed file's path */
    public static Path download(ServerAddress addr, String code, FileInfo info, Path dir,
                                Listener listener, CancelToken cancel) throws WeShareException {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new WeShareException(WeShareException.Kind.DISK, "Can't create the download folder: " + dir, e);
        }
        Path part = LocalFiles.partPath(dir, info);

        // Housekeeping before we trust whatever is on disk.
        long onDisk = LocalFiles.partialSize(dir, info);
        if (onDisk > 0 && !LocalFiles.metaMatches(dir, info)) {
            LocalFiles.discardPartial(dir, info); // partial belongs to some other file with the same name
        } else if (onDisk > info.size()) {
            LocalFiles.discardPartial(dir, info); // longer than the source: certainly not a prefix of it
        } else if (onDisk > 0 && onDisk == info.size()) {
            // Looks complete already (e.g. crashed right before the rename): finish it if the hash agrees.
            if (verifyAndFinish(dir, info, part, info.checksum(), listener)) return LocalFiles.finalPath(dir, info);
            LocalFiles.discardPartial(dir, info);
        }

        String expected = info.checksum();
        boolean restarted = false;
        while (true) {
            try {
                return attempt(addr, code, info, dir, part, expected, listener, cancel);
            } catch (SourceChanged sc) {
                if (restarted) {
                    throw new WeShareException(WeShareException.Kind.SERVER_ERROR,
                            "The file keeps changing on the server. Ask your assistant and try again.");
                }
                restarted = true;
                LocalFiles.discardPartial(dir, info);
                expected = null; // our remembered checksum is stale; trust whatever the server says now
                if (listener != null) listener.onStatus("File changed on the server — restarting from zero");
            }
        }
    }

    private static final class SourceChanged extends Exception {
        SourceChanged() {
            super(null, null, false, false);
        }
    }

    private static Path attempt(ServerAddress addr, String code, FileInfo info, Path dir, Path part,
                                String expectedChecksum, Listener listener, CancelToken cancel)
            throws WeShareException, SourceChanged {
        // The resume offset: re-read from disk at request time, never a cached counter.
        long offset = LocalFiles.partialSize(dir, info);

        try (Connection c = Connection.open(addr, code, cancel)) {
            JsonObject req = Protocol.message(Protocol.DOWNLOAD);
            req.addProperty("fileId", info.fileId());
            req.addProperty("offset", offset);
            if (expectedChecksum != null) req.addProperty("expectedChecksum", expectedChecksum);
            if (listener != null && offset > 0) listener.onProgress(offset, info.size(), 0);

            JsonObject reply = c.request(req);
            String type = Protocol.type(reply);
            if (Protocol.FILE_ERROR.equals(type)) {
                String reason = Protocol.str(reply, "reason");
                if (Protocol.SOURCE_CHANGED.equals(reason)) throw new SourceChanged();
                if (Protocol.INVALID_OFFSET.equals(reason)) {
                    // Our partial doesn't fit the server's file: start over once.
                    LocalFiles.discardPartial(dir, info);
                    throw new SourceChanged();
                }
                throw new WeShareException(WeShareException.Kind.SERVER_ERROR,
                        Protocol.FILE_NOT_FOUND.equals(reason)
                                ? "This file is no longer available in your package."
                                : "The server refused the download (" + reason + ").");
            }
            if (Protocol.ERROR.equals(type)) {
                throw new WeShareException(WeShareException.Kind.AUTH_FAILED, String.valueOf(Protocol.str(reply, "reason")));
            }
            if (!Protocol.FILE_START.equals(type)) {
                throw new WeShareException(WeShareException.Kind.SERVER_ERROR, "Unexpected reply from the server.");
            }
            long total = Protocol.num(reply, "totalSize", info.size());
            long serverOffset = Protocol.num(reply, "offset", offset);
            String checksum = Protocol.str(reply, "checksum");
            if (serverOffset != offset) {
                throw new WeShareException(WeShareException.Kind.SERVER_ERROR, "Server answered with a different offset.");
            }
            FileInfo effective = new FileInfo(info.fileId(), info.name(), total, checksum);
            LocalFiles.writeMeta(dir, effective);

            long remaining = total - offset;
            long received = 0;
            long t0 = System.nanoTime(), windowStart = t0, windowBytes = 0, lastUi = 0;
            double speed = 0;
            byte[] buf = new byte[Protocol.STREAM_BUFFER];

            try (RandomAccessFile raf = new RandomAccessFile(part.toFile(), "rw")) {
                raf.setLength(offset); // drop any torn tail; offset == current length
                raf.seek(offset);
                while (received < remaining) {
                    int n = c.in.read(buf, 0, (int) Math.min(buf.length, remaining - received));
                    if (n < 0) throw new EOFException("Connection closed mid-transfer");
                    raf.write(buf, 0, n);
                    received += n;
                    windowBytes += n;
                    long now = System.nanoTime();
                    if (now - windowStart >= 500_000_000L) { // ~2 samples/s, smoothed
                        double inst = windowBytes / ((now - windowStart) / 1e9);
                        speed = speed == 0 ? inst : speed * 0.5 + inst * 0.5;
                        windowStart = now;
                        windowBytes = 0;
                    }
                    if (listener != null && now - lastUi >= 80_000_000L) {
                        lastUi = now;
                        listener.onProgress(offset + received, total, speed);
                    }
                }
                raf.getFD().sync();
            } catch (IOException e) {
                if (cancel != null && cancel.isCancelled()) throw new WeShareException(WeShareException.Kind.CANCELLED, "Paused");
                if (isDiskError(e, part)) throw new WeShareException(WeShareException.Kind.DISK, "Can't write to disk: " + e.getMessage(), e);
                throw new WeShareException(WeShareException.Kind.CONNECTION_LOST, "Connection lost — you can resume", e);
            }
            if (listener != null) listener.onProgress(total, total, speed);

            JsonObject end = Protocol.read(c.in);
            if (!Protocol.FILE_END.equals(Protocol.type(end))) {
                throw new WeShareException(WeShareException.Kind.SERVER_ERROR, "Server didn't confirm the end of the file.");
            }
            if (!verifyAndFinish(dir, effective, part, checksum, listener)) {
                throw new WeShareException(WeShareException.Kind.CHECKSUM_MISMATCH,
                        "The downloaded file failed its integrity check. The partial file was kept — resume to fetch it again.");
            }
            return LocalFiles.finalPath(dir, info);
        } catch (IOException e) {
            if (cancel != null && cancel.isCancelled()) throw new WeShareException(WeShareException.Kind.CANCELLED, "Paused");
            throw new WeShareException(WeShareException.Kind.CONNECTION_LOST, "Connection lost — you can resume", e);
        }
    }

    private static boolean isDiskError(IOException e, Path part) {
        // Socket failures are SocketException / EOF / timeouts; anything else while a RandomAccessFile write
        // is in progress (e.g. "No space left on device") is a local disk problem.
        return !(e instanceof java.net.SocketException || e instanceof EOFException
                || e instanceof java.net.SocketTimeoutException) && e.getMessage() != null
                && (e.getMessage().contains("space") || e.getMessage().contains("denied") || e.getMessage().contains("read-only"));
    }

    /** Verifies size + SHA-256 and, only if both match, renames .part to its final name. */
    private static boolean verifyAndFinish(Path dir, FileInfo info, Path part, String checksum, Listener listener) {
        try {
            if (Files.size(part) != info.size()) return false;
            if (checksum != null) {
                if (listener != null) listener.onStatus("Verifying…");
                if (!checksum.equals(Checksums.sha256(part))) return false;
            }
            Path dest = LocalFiles.finalPath(dir, info);
            try {
                Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
            }
            LocalFiles.deleteMeta(dir, info);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
