package com.weshare.server;

import com.weshare.common.protocol.Protocol;

import java.nio.file.Path;

/** Headless entry point: {@code java -cp ... com.weshare.server.ServerMain [port] [dataDir]}. */
public final class ServerMain {
    private ServerMain() {}

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Protocol.DEFAULT_PORT;
        Path data = Path.of(args.length > 1 ? args[1] : "data");
        Repository repo = new Repository(data);
        WeShareServer server = new WeShareServer(repo);
        server.addListener(new ServerEventListener() {
            @Override
            public void onClientConnected(long id, String remote) {
                System.out.println("[+] #" + id + " connected from " + remote);
            }

            @Override
            public void onAuthenticated(long id, String gid, String name) {
                System.out.println("    #" + id + " authenticated as " + name);
            }

            @Override
            public void onDownloadStarted(long id, String fid, String name, long total, long offset) {
                System.out.println("    #" + id + " downloading " + name + " from byte " + offset + "/" + total);
            }

            @Override
            public void onDownloadComplete(long id, String fid) {
                System.out.println("    #" + id + " finished " + fid);
            }

            @Override
            public void onDownloadAborted(long id, String fid, long sent, long total) {
                System.out.println("    #" + id + " transfer aborted at " + sent + "/" + total);
            }

            @Override
            public void onClientDisconnected(long id) {
                System.out.println("[-] #" + id + " disconnected");
            }
        });
        server.start(port);
        System.out.println("WeShare server listening on port " + server.port() + " (data: " + repo.dataDir() + ")");
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join();
    }
}
