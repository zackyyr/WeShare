package com.weshare.common.util;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.function.Predicate;

/** Prefixed random ids ("g_1a2b3c4d") and access-code generation. */
public final class Ids {
    /** No 0/O/1/I/L so codes survive being read aloud and typed by hand. */
    public static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    public static final int CODE_LENGTH = 8;
    private static final SecureRandom RNG = new SecureRandom();

    private Ids() {}

    public static String newId(String prefix, Predicate<String> exists) {
        String id;
        do {
            byte[] b = new byte[4];
            RNG.nextBytes(b);
            id = prefix + HexFormat.of().formatHex(b);
        } while (exists.test(id));
        return id;
    }

    public static String newAccessCode(Predicate<String> exists) {
        String code;
        do {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) sb.append(CODE_ALPHABET.charAt(RNG.nextInt(CODE_ALPHABET.length())));
            code = sb.toString();
        } while (exists.test(code));
        return code;
    }

    /** Normalises user input: trims, strips spaces/dashes, upper-cases. */
    public static String normalizeCode(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[\\s\\-]", "").toUpperCase();
    }
}
