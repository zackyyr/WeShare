package com.weshare.client.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.weshare.common.protocol.Protocol;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The long-lived "I'm signed in" connection: authenticates once, answers LIST requests, and stays open
 * so the Asisten's dashboard can see this group is online. Downloads use their own connections.
 */
public final class PackageSession implements Closeable {
    private final ServerAddress addr;
    private final String code;
    private Connection conn;

    private PackageSession(ServerAddress addr, String code) {
        this.addr = addr;
        this.code = code;
    }

    public static PackageSession open(ServerAddress addr, String code) throws WeShareException {
        PackageSession s = new PackageSession(addr, code);
        s.conn = Connection.open(addr, code, null);
        return s;
    }

    /** Fetches the current file list; transparently reconnects once if the socket died in the meantime. */
    public synchronized PackageInfo refresh() throws WeShareException {
        for (int attempt = 0; ; attempt++) {
            try {
                if (conn == null) conn = Connection.open(addr, code, null);
                return list(conn);
            } catch (IOException e) {
                dropConnection();
                if (attempt >= 1) {
                    throw new WeShareException(WeShareException.Kind.CONNECTION_LOST,
                            "Connection lost while loading your files. Check the network and try again.", e);
                }
            }
        }
    }

    private static PackageInfo list(Connection c) throws IOException, WeShareException {
        JsonObject reply = c.request(Protocol.message(Protocol.LIST));
        String type = Protocol.type(reply);
        if (Protocol.ERROR.equals(type)) {
            throw new WeShareException(WeShareException.Kind.AUTH_FAILED,
                    "Your access code is no longer valid. Ask your assistant for the new one.");
        }
        if (!Protocol.FILE_LIST.equals(type)) {
            throw new WeShareException(WeShareException.Kind.SERVER_ERROR, "Unexpected reply from the server.");
        }
        List<FileInfo> files = new ArrayList<>();
        JsonArray arr = reply.has("files") && reply.get("files").isJsonArray() ? reply.getAsJsonArray("files") : new JsonArray();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            files.add(new FileInfo(Protocol.str(o, "fileId"), Protocol.str(o, "name"),
                    Protocol.num(o, "size", 0), Protocol.str(o, "checksum")));
        }
        boolean has = reply.has("hasPackage") ? reply.get("hasPackage").getAsBoolean() : c.hasPackage;
        String pkg = reply.has("packageName") && !reply.get("packageName").isJsonNull() ? Protocol.str(reply, "packageName") : null;
        return new PackageInfo(c.groupName, pkg, has, List.copyOf(files));
    }

    private void dropConnection() {
        if (conn != null) {
            Connection.closeQuietly(conn.socket);
            conn = null;
        }
    }

    @Override
    public synchronized void close() {
        if (conn != null) {
            conn.close();
            conn = null;
        }
    }
}
