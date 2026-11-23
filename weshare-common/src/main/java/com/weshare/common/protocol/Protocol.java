package com.weshare.common.protocol;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.StreamCorruptedException;
import java.nio.charset.StandardCharsets;

/**
 * Wire-level helpers. Control messages are JSON objects framed with a 4-byte big-endian
 * length prefix (see PROTOCOL.md). Raw file bytes are streamed by the callers directly.
 */
public final class Protocol {
    public static final int DEFAULT_PORT = 5050;
    /** Upper bound for a single control message; protects against garbage / hostile length prefixes. */
    public static final int MAX_CONTROL_MESSAGE = 4 * 1024 * 1024;
    /** Buffer size for the raw file streaming loops (both sides). */
    public static final int STREAM_BUFFER = 64 * 1024;

    // Client -> Server
    public static final String AUTH = "AUTH";
    public static final String LIST = "LIST";
    public static final String DOWNLOAD = "DOWNLOAD";
    public static final String CLOSE = "CLOSE";
    // Server -> Client
    public static final String AUTH_OK = "AUTH_OK";
    public static final String AUTH_FAIL = "AUTH_FAIL";
    public static final String FILE_LIST = "FILE_LIST";
    public static final String FILE_START = "FILE_START";
    public static final String FILE_END = "FILE_END";
    public static final String FILE_ERROR = "FILE_ERROR";
    public static final String ERROR = "ERROR";

    // FILE_ERROR reason codes
    public static final String FILE_NOT_FOUND = "FILE_NOT_FOUND";
    public static final String INVALID_OFFSET = "INVALID_OFFSET";
    public static final String SOURCE_CHANGED = "SOURCE_CHANGED";

    private Protocol() {}

    public static JsonObject message(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        return o;
    }

    /** Writes one framed control message and flushes. */
    public static void write(DataOutputStream out, JsonObject msg) throws IOException {
        byte[] bytes = msg.toString().getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }

    /** Reads exactly one framed control message. Throws EOFException if the peer closed cleanly. */
    public static JsonObject read(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len <= 0 || len > MAX_CONTROL_MESSAGE) {
            throw new StreamCorruptedException("Invalid control message length: " + len);
        }
        byte[] buf = new byte[len];
        in.readFully(buf);
        try {
            var el = JsonParser.parseString(new String(buf, StandardCharsets.UTF_8));
            if (!el.isJsonObject()) throw new StreamCorruptedException("Control message is not a JSON object");
            return el.getAsJsonObject();
        } catch (com.google.gson.JsonParseException e) {
            throw new StreamCorruptedException("Malformed control message: " + e.getMessage());
        }
    }

    public static String type(JsonObject msg) {
        var t = msg.get("type");
        return t != null && t.isJsonPrimitive() ? t.getAsString() : "";
    }

    public static String str(JsonObject msg, String key) {
        var v = msg.get(key);
        return v != null && v.isJsonPrimitive() ? v.getAsString() : null;
    }

    public static long num(JsonObject msg, String key, long def) {
        var v = msg.get(key);
        if (v == null || !v.isJsonPrimitive()) return def;
        try {
            return v.getAsLong();
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
