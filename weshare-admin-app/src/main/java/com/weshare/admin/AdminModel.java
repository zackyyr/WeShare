package com.weshare.admin;

import com.weshare.common.model.FileBundle;
import com.weshare.common.model.Group;
import com.weshare.common.protocol.Protocol;
import com.weshare.server.Repository;
import com.weshare.server.ServerEventListener;
import com.weshare.server.WeShareServer;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.IOException;
import java.net.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

/**
 * Everything the admin UI observes. Server callbacks arrive on server threads and are marshalled to the
 * JavaFX Application Thread here, so views only ever touch this model from the FX thread.
 */
public final class AdminModel {
    /** One file transfer in flight (one per download connection). */
    public static final class Transfer {
        public final long sessionId;
        public final String fileId;
        public final String fileName;
        public final long offset;
        public final LongProperty done = new SimpleLongProperty();
        public final long total;
        public final DoubleProperty speed = new SimpleDoubleProperty();

        Transfer(long sessionId, String fileId, String fileName, long total, long offset) {
            this.sessionId = sessionId;
            this.fileId = fileId;
            this.fileName = fileName;
            this.total = total;
            this.offset = offset;
            this.done.set(offset);
        }
    }

    /** A group that currently has at least one live connection. */
    public static final class GroupActivity {
        public final String groupId;
        public final StringProperty groupName = new SimpleStringProperty();
        public final Instant connectedSince = Instant.now();
        public final Set<Long> sessionIds = new HashSet<>();
        public final ObservableList<Transfer> transfers = FXCollections.observableArrayList();

        GroupActivity(String groupId, String name) {
            this.groupId = groupId;
            this.groupName.set(name);
        }
    }

    public record LogEntry(Instant at, String kind, String text) {}

    public final Repository repo;
    public final WeShareServer server;

    public final ObservableList<Group> groups = FXCollections.observableArrayList();
    public final ObservableList<FileBundle> packages = FXCollections.observableArrayList();
    public final ObservableList<GroupActivity> activity = FXCollections.observableArrayList();
    public final ObservableList<LogEntry> log = FXCollections.observableArrayList();

    public final BooleanProperty running = new SimpleBooleanProperty(false);
    public final IntegerProperty port = new SimpleIntegerProperty(Protocol.DEFAULT_PORT);
    public final StringProperty lanAddress = new SimpleStringProperty("127.0.0.1");
    /** Bumped whenever connection/transfer state changes (not on every progress tick). */
    public final IntegerProperty activityTick = new SimpleIntegerProperty();
    public final LongProperty throttleKbPerSec = new SimpleLongProperty(0);

    private final Map<Long, String> sessionGroup = new HashMap<>();   // sessionId -> groupId (authenticated only)
    private final Map<Long, Transfer> transferBySession = new HashMap<>();

    public AdminModel(Path dataDir) {
        this.repo = new Repository(dataDir);
        this.server = new WeShareServer(repo);
        this.lanAddress.set(detectLanAddress());
        reload();
        server.addListener(new Bridge());
    }

    // ------------------------------------------------------------------ server control

    public void startServer() throws IOException {
        server.start(port.get());
        running.set(true);
        port.set(server.port());
    }

    public void stopServer() {
        server.stop();
        running.set(false);
        activity.clear();
        sessionGroup.clear();
        transferBySession.clear();
        activityTick.set(activityTick.get() + 1);
    }

    public void shutdown() {
        server.stop();
    }

    public String addressText() {
        return lanAddress.get() + ":" + port.get();
    }

    public void setThrottleKb(long kb) {
        throttleKbPerSec.set(kb);
        server.setThrottleBytesPerSecond(kb * 1024);
    }

    // ------------------------------------------------------------------ data

    public void reload() {
        groups.setAll(repo.groups());
        packages.setAll(repo.packages());
    }

    public Optional<FileBundle> packageOf(Group g) {
        return repo.findPackage(g.packageId());
    }

    public GroupActivity activityOf(String groupId) {
        for (GroupActivity a : activity) if (a.groupId.equals(groupId)) return a;
        return null;
    }

    private void addLog(String kind, String text) {
        log.add(0, new LogEntry(Instant.now(), kind, text));
        while (log.size() > 40) log.remove(log.size() - 1);
    }

    private void tick() {
        activityTick.set(activityTick.get() + 1);
    }

    /** Best guess at the address students should type: first site-local IPv4 on an up, non-loopback NIC. */
    static String detectLanAddress() {
        String forced = System.getProperty("weshare.host"); // -Dweshare.host=192.168.1.42 overrides detection
        if (forced != null && !forced.isBlank()) return forced.trim();
        try {
            String fallback = null;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        if (a.isSiteLocalAddress()) {
                            String n = ni.getName();
                            if (n.startsWith("en") || n.startsWith("eth") || n.startsWith("wl") || n.startsWith("wlan")) {
                                return a.getHostAddress();
                            }
                            if (fallback == null) fallback = a.getHostAddress();
                        }
                    }
                }
            }
            if (fallback != null) return fallback;
            return InetAddress.getLocalHost().getHostAddress();
        } catch (IOException | RuntimeException e) {
            return "127.0.0.1";
        }
    }

    // ------------------------------------------------------------------ server -> FX thread bridge

    private final class Bridge implements ServerEventListener {
        @Override
        public void onAuthenticated(long sessionId, String groupId, String groupName) {
            Platform.runLater(() -> {
                sessionGroup.put(sessionId, groupId);
                GroupActivity a = activityOf(groupId);
                if (a == null) {
                    a = new GroupActivity(groupId, groupName);
                    activity.add(a);
                    addLog("connect", groupName + " connected");
                }
                a.groupName.set(groupName);
                a.sessionIds.add(sessionId);
                tick();
            });
        }

        @Override
        public void onDownloadStarted(long sessionId, String fileId, String fileName, long total, long offset) {
            Platform.runLater(() -> {
                String gid = sessionGroup.get(sessionId);
                GroupActivity a = gid == null ? null : activityOf(gid);
                if (a == null) return;
                Transfer t = new Transfer(sessionId, fileId, fileName, total, offset);
                transferBySession.put(sessionId, t);
                a.transfers.add(t);
                if (offset > 0) {
                    addLog("resume", a.groupName.get() + " resumed " + fileName + " at " + (int) (offset * 100.0 / Math.max(1, total)) + "%");
                } else {
                    addLog("start", a.groupName.get() + " started " + fileName);
                }
                tick();
            });
        }

        @Override
        public void onDownloadProgress(long sessionId, String fileId, long bytesSent, long totalBytes, double bps) {
            Platform.runLater(() -> {
                Transfer t = transferBySession.get(sessionId);
                if (t != null && t.fileId.equals(fileId)) {
                    t.done.set(bytesSent);
                    t.speed.set(bps);
                }
            });
        }

        @Override
        public void onDownloadComplete(long sessionId, String fileId) {
            Platform.runLater(() -> endTransfer(sessionId, true));
        }

        @Override
        public void onDownloadAborted(long sessionId, String fileId, long bytesSent, long totalBytes) {
            Platform.runLater(() -> endTransfer(sessionId, false));
        }

        @Override
        public void onClientDisconnected(long sessionId) {
            Platform.runLater(() -> {
                transferBySession.remove(sessionId); // already ended if it was streaming
                String gid = sessionGroup.remove(sessionId);
                if (gid == null) return;
                GroupActivity a = activityOf(gid);
                if (a == null) return;
                a.sessionIds.remove(sessionId);
                a.transfers.removeIf(t -> t.sessionId == sessionId);
                if (a.sessionIds.isEmpty()) {
                    activity.remove(a);
                    addLog("disconnect", a.groupName.get() + " went offline");
                }
                tick();
            });
        }

        private void endTransfer(long sessionId, boolean completed) {
            Transfer t = transferBySession.remove(sessionId);
            if (t == null) return;
            String gid = sessionGroup.get(sessionId);
            GroupActivity a = gid == null ? null : activityOf(gid);
            if (a != null) {
                a.transfers.remove(t);
                if (completed) {
                    addLog("done", a.groupName.get() + " finished " + t.fileName);
                } else {
                    int pct = (int) (t.done.get() * 100.0 / Math.max(1, t.total));
                    addLog("drop", a.groupName.get() + " lost connection during " + t.fileName + " (" + pct + "%)");
                }
            }
            tick();
        }
    }
}
