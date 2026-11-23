package com.weshare.client.net;

import com.google.gson.Gson;
import com.weshare.common.util.FileNames;

import java.io.IOException;
import java.nio.file.*;

/**
 * Where downloads live on the student's disk.
 * <pre>
 *   &lt;dir&gt;/name            completed file
 *   &lt;dir&gt;/name.part       partial bytes (its size on disk IS the resume offset)
 *   &lt;dir&gt;/name.part.meta  tiny sidecar: which remote file/checksum the partial belongs to
 * </pre>
 * The sidecar only guards against resuming a partial that belongs to a *different* file with the same
 * name; it is never used as the offset source.
 */
public final class LocalFiles {
    private static final Gson GSON = new Gson();

    private record Meta(String fileId, String checksum, long size) {}

    private LocalFiles() {}

    public static Path finalPath(Path dir, FileInfo f) {
        return dir.resolve(FileNames.sanitize(f.name()));
    }

    public static Path partPath(Path dir, FileInfo f) {
        return dir.resolve(FileNames.sanitize(f.name()) + ".part");
    }

    private static Path metaPath(Path dir, FileInfo f) {
        return dir.resolve(FileNames.sanitize(f.name()) + ".part.meta");
    }

    /** Fresh read from the filesystem every call (FR7.2): 0 when there is no partial file. */
    public static long partialSize(Path dir, FileInfo f) {
        try {
            Path p = partPath(dir, f);
            return Files.isRegularFile(p) ? Files.size(p) : 0;
        } catch (IOException e) {
            return 0;
        }
    }

    public static boolean isComplete(Path dir, FileInfo f) {
        try {
            Path p = finalPath(dir, f);
            return Files.isRegularFile(p) && Files.size(p) == f.size();
        } catch (IOException e) {
            return false;
        }
    }

    static void writeMeta(Path dir, FileInfo f) {
        try {
            Files.writeString(metaPath(dir, f), GSON.toJson(new Meta(f.fileId(), f.checksum(), f.size())));
        } catch (IOException ignored) {
            // purely a convenience guard
        }
    }

    /** True when the partial on disk may be resumed for this remote file (no sidecar = trust the server-side check). */
    static boolean metaMatches(Path dir, FileInfo f) {
        Path m = metaPath(dir, f);
        if (!Files.exists(m)) return true;
        try {
            Meta meta = GSON.fromJson(Files.readString(m), Meta.class);
            return meta != null && f.checksum() != null && f.checksum().equals(meta.checksum());
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    public static void discardPartial(Path dir, FileInfo f) {
        try {
            Files.deleteIfExists(partPath(dir, f));
            Files.deleteIfExists(metaPath(dir, f));
        } catch (IOException ignored) {
        }
    }

    static void deleteMeta(Path dir, FileInfo f) {
        try {
            Files.deleteIfExists(metaPath(dir, f));
        } catch (IOException ignored) {
        }
    }
}
