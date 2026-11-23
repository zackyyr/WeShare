package com.weshare.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.weshare.common.model.FileBundle;
import com.weshare.common.model.FileEntry;
import com.weshare.common.model.Group;
import com.weshare.common.protocol.Protocol;
import com.weshare.common.util.Ids;

import java.io.*;
import java.net.Socket;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Per-connection handler. Reads one request, answers it, loops until the client leaves or the
 * socket dies. Sessions share no mutable state except through the thread-safe {@link Repository}.
 */
class ClientSession implements Runnable {
    private static final int MAX_AUTH_ATTEMPTS = 8;

    private final WeShareServer server;
    private final Repository repo;
    private final Socket socket;
    private final long id;
    private DataInputStream in;
    private DataOutputStream out;

    private String groupId;      // set after successful AUTH
    private String authedCode;   // the code that was used; re-checked on every request (FR1.3)
    private int failedAuths;

    ClientSession(WeShareServer server, Socket socket, long id) {
        this.server = server;
        this.repo = server.repository();
        this.socket = socket;
        this.id = id;
    }

    @Override
    public void run() {
        String remote = String.valueOf(socket.getRemoteSocketAddress());
        server.fire(l -> l.onClientConnected(id, remote));
        try {
            in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), Protocol.STREAM_BUFFER));
            out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), Protocol.STREAM_BUFFER));
            loop();
        } catch (EOFException e) {
            // client went away between requests: perfectly normal
        } catch (IOException e) {
            // reset / broken pipe / malformed frame: treat as disconnect
        } catch (RuntimeException e) {
            System.err.println("[weshare] session " + id + " crashed: " + e);
        } finally {
            closeQuietly();
            server.sessionEnded(this);
            server.fire(l -> l.onClientDisconnected(id));
        }
    }

    private void loop() throws IOException {
        while (true) {
            JsonObject msg = Protocol.read(in);
            String type = Protocol.type(msg);
            switch (type) {
                case Protocol.AUTH -> handleAuth(msg);
                case Protocol.LIST -> {
                    Group g = requireAuth();
                    if (g == null) return;
                    handleList(g);
                }
                case Protocol.DOWNLOAD -> {
                    Group g = requireAuth();
                    if (g == null) return;
                    handleDownload(g, msg);
                }
                case Protocol.CLOSE -> {
                    return;
                }
                default -> sendError("Unknown command");
            }
        }
    }

    // ------------------------------------------------------------------ auth

    private void handleAuth(JsonObject msg) throws IOException {
        String code = Ids.normalizeCode(Protocol.str(msg, "code"));
        Optional<Group> g = repo.findGroupByCode(code);
        if (g.isEmpty()) {
            JsonObject r = Protocol.message(Protocol.AUTH_FAIL);
            r.addProperty("reason", "Invalid access code");
            Protocol.write(out, r);
            if (++failedAuths >= MAX_AUTH_ATTEMPTS) throw new IOException("too many failed auth attempts");
            return;
        }
        Group group = g.get();
        groupId = group.id();
        authedCode = code;
        Optional<FileBundle> pkg = repo.findPackage(group.packageId());
        JsonObject r = Protocol.message(Protocol.AUTH_OK);
        r.addProperty("groupName", group.name());
        r.addProperty("packageName", pkg.map(FileBundle::name).orElse(null));
        r.addProperty("hasPackage", pkg.isPresent());
        Protocol.write(out, r);
        server.fire(l -> l.onAuthenticated(id, group.id(), group.name()));
    }

    /**
     * Returns the group this session is authorised as, *re-validated against the live config*:
     * if the code was regenerated or the group deleted, the session loses access on its next request.
     * Sends an ERROR and returns null when access is denied (caller should then end the session).
     */
    private Group requireAuth() throws IOException {
        if (groupId == null) {
            sendError("Not authenticated");
            return null; // doc: server "may close the connection"
        }
        Optional<Group> g = repo.findGroup(groupId);
        if (g.isEmpty() || !g.get().accessCode().equals(authedCode)) {
            sendError("Access code is no longer valid");
            return null;
        }
        return g.get();
    }

    // ------------------------------------------------------------------ list

    private void handleList(Group g) throws IOException {
        Optional<FileBundle> pkg = repo.findPackage(g.packageId());
        JsonArray files = new JsonArray();
        pkg.ifPresent(p -> {
            for (FileEntry f : p.files()) {
                JsonObject o = new JsonObject();
                o.addProperty("fileId", f.id());
                o.addProperty("name", f.name());
                o.addProperty("size", f.size());
                o.addProperty("checksum", f.checksum());
                files.add(o);
            }
        });
        JsonObject r = Protocol.message(Protocol.FILE_LIST);
        r.addProperty("hasPackage", pkg.isPresent());
        r.addProperty("packageName", pkg.map(FileBundle::name).orElse(null));
        r.add("files", files);
        Protocol.write(out, r);
    }

    // ------------------------------------------------------------------ download / resume

    private void handleDownload(Group g, JsonObject msg) throws IOException {
        String fileId = Protocol.str(msg, "fileId");
        long offset = Protocol.num(msg, "offset", 0);
        String expectedChecksum = Protocol.str(msg, "expectedChecksum");

        // (a) resolve strictly inside the session's own package; out-of-scope == non-existent
        Optional<FileEntry> entryOpt = fileId == null || g.packageId() == null
                ? Optional.empty()
                : repo.verifyForServing(g.packageId(), fileId); // (b) also re-checks file on disk
        if (entryOpt.isEmpty()) {
            fileError(fileId, Protocol.FILE_NOT_FOUND);
            return;
        }
        FileEntry entry = entryOpt.get();

        // (b) client's remembered checksum vs the server's current truth
        if (expectedChecksum != null && !expectedChecksum.equals(entry.checksum())) {
            fileError(fileId, Protocol.SOURCE_CHANGED);
            return;
        }
        // (c) offset sanity
        long total = entry.size();
        if (offset < 0 || offset > total) {
            fileError(fileId, Protocol.INVALID_OFFSET);
            return;
        }

        JsonObject start = Protocol.message(Protocol.FILE_START);
        start.addProperty("fileId", entry.id());
        start.addProperty("totalSize", total);
        start.addProperty("offset", offset);
        start.addProperty("checksum", entry.checksum());
        Protocol.write(out, start);

        long sent = offset;
        server.fire(l -> l.onDownloadStarted(id, entry.id(), entry.name(), total, start.get("offset").getAsLong()));
        boolean completed = false;
        try {
            sent = stream(entry, offset, total);
            completed = true;
        } finally {
            if (!completed) {
                // exception in flight == the connection broke mid-stream: that *is* the abort signal
                long reached = lastReported;
                server.fire(l -> l.onDownloadAborted(id, entry.id(), reached, total));
            }
        }

        JsonObject end = Protocol.message(Protocol.FILE_END);
        end.addProperty("fileId", entry.id());
        end.addProperty("checksum", entry.checksum());
        Protocol.write(out, end);
        final long finalSent = sent;
        server.fire(l -> {
            l.onDownloadProgress(id, entry.id(), finalSent, total, 0);
            l.onDownloadComplete(id, entry.id());
        });
    }

    private volatile long lastReported;

    /** (d) seek to offset, then manual bounded-buffer copy loop. Returns the absolute position reached. */
    private long stream(FileEntry entry, long offset, long total) throws IOException {
        Path path = repo.resolveStored(entry);
        byte[] buf = new byte[Protocol.STREAM_BUFFER];
        long pos = offset;
        long lastEventNanos = System.nanoTime();
        long lastEventPos = offset;
        // Pacing baseline: restarted whenever the throttle setting changes, so switching the limit on or off
        // mid-transfer takes effect immediately instead of "catching up" on the average since the start.
        long rate = -1, paceT0 = 0, paceB0 = 0;
        lastReported = offset;

        try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r")) {
            raf.seek(offset);
            while (pos < total) {
                int want = (int) Math.min(buf.length, total - pos);
                int n = raf.read(buf, 0, want);
                if (n < 0) throw new EOFException("Source file shrank while streaming");
                out.write(buf, 0, n);
                pos += n;
                lastReported = pos;

                long limit = server.throttleBytesPerSecond();
                if (limit != rate) {
                    rate = limit;
                    paceT0 = System.nanoTime();
                    paceB0 = pos;
                }
                if (rate > 0) pace(pos - paceB0, paceT0, rate);

                long now = System.nanoTime();
                if (now - lastEventNanos >= 250_000_000L) {
                    double bps = (pos - lastEventPos) / ((now - lastEventNanos) / 1e9); // recent speed, not lifetime average
                    lastEventNanos = now;
                    lastEventPos = pos;
                    final long p = pos;
                    server.fire(l -> l.onDownloadProgress(id, entry.id(), p, total, bps));
                }
            }
            out.flush();
        }
        return pos;
    }

    /** Sleeps just enough to hold the average rate at {@code bytesPerSecond}. */
    private static void pace(long bytesSoFar, long startNanos, long bytesPerSecond) throws IOException {
        long expectedNanos = (long) (bytesSoFar * 1e9 / bytesPerSecond);
        long sleepNanos = expectedNanos - (System.nanoTime() - startNanos);
        if (sleepNanos > 1_000_000L) {
            try {
                Thread.sleep(sleepNanos / 1_000_000L, (int) (sleepNanos % 1_000_000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Server stopping");
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private void fileError(String fileId, String reason) throws IOException {
        JsonObject r = Protocol.message(Protocol.FILE_ERROR);
        r.addProperty("fileId", fileId);
        r.addProperty("reason", reason);
        Protocol.write(out, r);
    }

    private void sendError(String reason) throws IOException {
        JsonObject r = Protocol.message(Protocol.ERROR);
        r.addProperty("reason", reason);
        Protocol.write(out, r);
    }

    void closeQuietly() {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
