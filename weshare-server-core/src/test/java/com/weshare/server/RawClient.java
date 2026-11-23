package com.weshare.server;

import com.google.gson.JsonObject;
import com.weshare.common.protocol.Protocol;

import java.io.*;
import java.net.Socket;
import java.nio.file.*;

/** Minimal raw-socket client that speaks the wire protocol exactly as documented (no shortcuts). */
final class RawClient implements AutoCloseable {
    final Socket socket;
    final DataInputStream in;
    final DataOutputStream out;

    RawClient(int port) throws IOException {
        socket = new Socket("127.0.0.1", port);
        in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    JsonObject request(JsonObject msg) throws IOException {
        Protocol.write(out, msg);
        return Protocol.read(in);
    }

    JsonObject auth(String code) throws IOException {
        JsonObject m = Protocol.message(Protocol.AUTH);
        m.addProperty("code", code);
        return request(m);
    }

    JsonObject list() throws IOException {
        return request(Protocol.message(Protocol.LIST));
    }

    JsonObject sendDownload(String fileId, long offset, String expectedChecksum) throws IOException {
        JsonObject m = Protocol.message(Protocol.DOWNLOAD);
        m.addProperty("fileId", fileId);
        m.addProperty("offset", offset);
        if (expectedChecksum != null) m.addProperty("expectedChecksum", expectedChecksum);
        return request(m);
    }

    /** Reads exactly {@code n} raw bytes, appending to {@code dest}; stops early (and returns count) after {@code stopAfter}. */
    long readRaw(long n, Path dest, long stopAfter) throws IOException {
        long got = 0;
        byte[] buf = new byte[32 * 1024];
        try (OutputStream os = Files.newOutputStream(dest, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            while (got < n && got < stopAfter) {
                int r = in.read(buf, 0, (int) Math.min(buf.length, Math.min(n - got, stopAfter - got)));
                if (r < 0) throw new EOFException();
                os.write(buf, 0, r);
                got += r;
            }
        }
        return got;
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
