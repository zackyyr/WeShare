package com.weshare.client.net;

/** Failure with a human-readable message (never a raw stack trace in the UI) and a machine-readable kind. */
public class WeShareException extends Exception {
    public enum Kind { UNREACHABLE, AUTH_FAILED, CONNECTION_LOST, SERVER_ERROR, CHECKSUM_MISMATCH, DISK, CANCELLED }

    private final Kind kind;

    public WeShareException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public WeShareException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
