package com.weshare.server;

/**
 * Observer for connection / transfer activity. Callbacks fire on server threads (one per client),
 * so UI code must marshal to its own thread. All methods have empty defaults.
 */
public interface ServerEventListener {
    default void onServerStarted(int port) {}

    default void onServerStopped() {}

    default void onClientConnected(long sessionId, String remoteAddress) {}

    default void onAuthenticated(long sessionId, String groupId, String groupName) {}

    default void onDownloadStarted(long sessionId, String fileId, String fileName, long totalBytes, long offset) {}

    default void onDownloadProgress(long sessionId, String fileId, long bytesSent, long totalBytes, double bytesPerSecond) {}

    default void onDownloadComplete(long sessionId, String fileId) {}

    /** The connection broke (or the server stopped) while a file was streaming. */
    default void onDownloadAborted(long sessionId, String fileId, long bytesSent, long totalBytes) {}

    default void onClientDisconnected(long sessionId) {}
}
