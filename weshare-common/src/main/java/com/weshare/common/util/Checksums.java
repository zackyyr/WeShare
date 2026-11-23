package com.weshare.common.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.LongConsumer;

/** SHA-256 helpers. Checksums are always rendered as {@code sha256:<hex>}. */
public final class Checksums {
    public static final String PREFIX = "sha256:";

    private Checksums() {}

    public static String sha256(Path file) throws IOException {
        return sha256(file, null);
    }

    /** @param onBytes optional callback receiving the running count of bytes hashed */
    public static String sha256(Path file, LongConsumer onBytes) throws IOException {
        MessageDigest md = newDigest();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[256 * 1024];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
                total += n;
                if (onBytes != null) onBytes.accept(total);
            }
        }
        return PREFIX + HexFormat.of().formatHex(md.digest());
    }

    public static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String format(MessageDigest md) {
        return PREFIX + HexFormat.of().formatHex(md.digest());
    }
}
