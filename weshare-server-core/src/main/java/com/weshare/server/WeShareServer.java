package com.weshare.server;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

/**
 * The WeShare TCP server. One accept loop on a dedicated thread; every accepted socket is handed to
 * a virtual-thread-per-task executor which runs a {@link ClientSession}. See the server-core README
 * for why virtual threads were chosen.
 */
public class WeShareServer {
    private final Repository repository;
    private final List<ServerEventListener> listeners = new CopyOnWriteArrayList<>();
    private final Set<ClientSession> sessions = ConcurrentHashMap.newKeySet();
    private final AtomicLong sessionIds = new AtomicLong();

    private volatile long throttleBytesPerSecond = 0;
    private volatile ServerSocket serverSocket;
    private volatile ExecutorService executor;
    private volatile Thread acceptThread;

    public WeShareServer(Repository repository) {
        this.repository = repository;
    }

    public Repository repository() {
        return repository;
    }

    public void addListener(ServerEventListener l) {
        listeners.add(l);
    }

    public void removeListener(ServerEventListener l) {
        listeners.remove(l);
    }

    /** Per-session send-rate cap in bytes/s (0 = unlimited). Handy to make resume demos easy to trigger. */
    public void setThrottleBytesPerSecond(long bytesPerSecond) {
        this.throttleBytesPerSecond = Math.max(0, bytesPerSecond);
    }

    public long throttleBytesPerSecond() {
        return throttleBytesPerSecond;
    }

    public synchronized void start(int port) throws IOException {
        if (isRunning()) throw new IllegalStateException("Server already running");
        ServerSocket ss = new ServerSocket();
        ss.setReuseAddress(true);
        ss.bind(new InetSocketAddress(port));
        serverSocket = ss;
        executor = Executors.newVirtualThreadPerTaskExecutor();
        Thread t = new Thread(() -> acceptLoop(ss), "weshare-accept");
        t.setDaemon(true);
        acceptThread = t;
        t.start();
        fire(l -> l.onServerStarted(ss.getLocalPort()));
    }

    public synchronized void stop() {
        ServerSocket ss = serverSocket;
        if (ss == null) return;
        serverSocket = null;
        try {
            ss.close();
        } catch (IOException ignored) {
        }
        for (ClientSession s : sessions) s.closeQuietly();
        ExecutorService ex = executor;
        if (ex != null) ex.shutdownNow();
        executor = null;
        fire(ServerEventListener::onServerStopped);
    }

    public boolean isRunning() {
        ServerSocket ss = serverSocket;
        return ss != null && !ss.isClosed();
    }

    public int port() {
        ServerSocket ss = serverSocket;
        return ss == null ? -1 : ss.getLocalPort();
    }

    public int activeSessionCount() {
        return sessions.size();
    }

    private void acceptLoop(ServerSocket ss) {
        while (!ss.isClosed()) {
            try {
                Socket socket = ss.accept();
                socket.setTcpNoDelay(true);
                socket.setKeepAlive(true);
                ClientSession session = new ClientSession(this, socket, sessionIds.incrementAndGet());
                sessions.add(session);
                ExecutorService ex = executor;
                if (ex == null) {
                    session.closeQuietly();
                    break;
                }
                ex.execute(session);
            } catch (IOException e) {
                if (ss.isClosed()) break;
                System.err.println("[weshare] accept failed: " + e.getMessage());
            } catch (RuntimeException e) { // e.g. RejectedExecutionException during shutdown
                if (ss.isClosed()) break;
                System.err.println("[weshare] accept loop error: " + e);
            }
        }
    }

    void sessionEnded(ClientSession s) {
        sessions.remove(s);
    }

    void fire(java.util.function.Consumer<ServerEventListener> call) {
        for (ServerEventListener l : listeners) {
            try {
                call.accept(l);
            } catch (RuntimeException e) {
                System.err.println("[weshare] listener threw: " + e);
            }
        }
    }
}
