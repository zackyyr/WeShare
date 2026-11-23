package com.weshare.client.net;

import com.google.gson.JsonObject;
import com.weshare.common.protocol.Protocol;
import com.weshare.common.util.Ids;

import java.io.*;
import java.net.*;

/** One authenticated TCP connection to a WeShare server. */
final class Connection implements Closeable {
    static final int CONNECT_TIMEOUT_MS = 5_000;
    static final int READ_TIMEOUT_MS = 20_000;

    final Socket socket;
    final DataInputStream in;
    final DataOutputStream out;
    final String groupName;
    final String packageName;
    final boolean hasPackage;

    private Connection(Socket socket, DataInputStream in, DataOutputStream out, JsonObject authOk) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.groupName = Protocol.str(authOk, "groupName");
        this.packageName = authOk.get("packageName") == null || authOk.get("packageName").isJsonNull() ? null : Protocol.str(authOk, "packageName");
        var hp = authOk.get("hasPackage");
        this.hasPackage = hp != null && hp.isJsonPrimitive() ? hp.getAsBoolean() : packageName != null;
    }

    static Connection open(ServerAddress addr, String code, CancelToken cancel) throws WeShareException {
        Socket s = new Socket();
        try {
            if (cancel != null) cancel.attach(s);
            try {
                s.connect(new InetSocketAddress(addr.host(), addr.port()), CONNECT_TIMEOUT_MS);
            } catch (IOException e) {
                closeQuietly(s);
                if (cancel != null && cancel.isCancelled()) throw new WeShareException(WeShareException.Kind.CANCELLED, "Cancelled");
                throw new WeShareException(WeShareException.Kind.UNREACHABLE, unreachableMessage(addr, e), e);
            }
            s.setTcpNoDelay(true);
            s.setSoTimeout(READ_TIMEOUT_MS);
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), Protocol.STREAM_BUFFER));
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream(), Protocol.STREAM_BUFFER));

            JsonObject auth = Protocol.message(Protocol.AUTH);
            auth.addProperty("code", Ids.normalizeCode(code));
            Protocol.write(out, auth);
            JsonObject reply = Protocol.read(in);
            switch (Protocol.type(reply)) {
                case Protocol.AUTH_OK -> {
                    return new Connection(s, in, out, reply);
                }
                case Protocol.AUTH_FAIL -> {
                    closeQuietly(s);
                    throw new WeShareException(WeShareException.Kind.AUTH_FAILED,
                            "That access code isn't valid. Check it with your assistant and try again.");
                }
                default -> {
                    closeQuietly(s);
                    throw new WeShareException(WeShareException.Kind.SERVER_ERROR,
                            "Unexpected reply from the server. Is that really a WeShare server?");
                }
            }
        } catch (WeShareException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            closeQuietly(s);
            throw new WeShareException(WeShareException.Kind.UNREACHABLE,
                    "The server at " + addr + " didn't answer in time.", e);
        } catch (IOException e) {
            closeQuietly(s);
            if (cancel != null && cancel.isCancelled()) throw new WeShareException(WeShareException.Kind.CANCELLED, "Cancelled");
            throw new WeShareException(WeShareException.Kind.CONNECTION_LOST,
                    "Connection lost while signing in. Please try again.", e);
        }
    }

    static String unreachableMessage(ServerAddress addr, IOException e) {
        if (e instanceof UnknownHostException) return "Can't find \"" + addr.host() + "\". Check the address.";
        if (e instanceof SocketTimeoutException) return "Can't reach the server at " + addr + " (timed out). Same Wi-Fi?";
        return "Can't reach the server at " + addr + ". Check the address and that the server is running.";
    }

    JsonObject request(JsonObject msg) throws IOException {
        Protocol.write(out, msg);
        return Protocol.read(in);
    }

    static void closeQuietly(Socket s) {
        try {
            s.close();
        } catch (IOException ignored) {
        }
    }

    @Override
    public void close() {
        try {
            JsonObject bye = Protocol.message(Protocol.CLOSE);
            Protocol.write(out, bye);
        } catch (IOException ignored) {
        }
        closeQuietly(socket);
    }
}
