package com.weshare.client;

import com.weshare.client.net.*;
import com.weshare.common.util.Format;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Post-auth screen: header with group/package, then the file list with per-file download state. */
final class PackageView {
    private final ClientApp app;
    private final Prefs prefs;
    private final Ui.Overlay overlay;
    private final ServerAddress addr;
    private final String code;
    private final PackageSession session;
    private final ExecutorService pool = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "weshare-download");
        t.setDaemon(true);
        return t;
    });

    private Node root;
    private final VBox holder = new VBox(18);
    private final Map<String, FileRow> rows = new LinkedHashMap<>();
    private final Label folderLabel = Ui.label("", "code-text");
    private final Label subtitle = Ui.label("", "page-subtitle");
    private PackageInfo info;
    private Button downloadAll;

    PackageView(ClientApp app, Prefs prefs, Ui.Overlay overlay, ServerAddress addr, String code,
                PackageSession session, PackageInfo info) {
        this.app = app;
        this.prefs = prefs;
        this.overlay = overlay;
        this.addr = addr;
        this.code = code;
        this.session = session;
        this.info = info;
        build();
        applyInfo(info);
    }

    Node root() {
        return root;
    }

    void shutdown() {
        for (FileRow r : rows.values()) r.pause();
        pool.shutdownNow();
        Thread t = new Thread(session::close, "weshare-close");
        t.setDaemon(true);
        t.start();
    }

    private void build() {
        // ---- top bar: logo / connected address / group ... refresh + download all
        HBox conn = Ui.pill(Ui.dot("online"), Ui.label(addr.toString(), "body"));
        conn.setPadding(new Insets(9, 18, 9, 16));
        HBox grp = Ui.pill(Ui.label(info.groupName(), "body"));
        grp.setPadding(new Insets(9, 18, 9, 18));
        downloadAll = Ui.primary("Download all", "download", this::downloadAll);
        Button refresh = Ui.secondary("Refresh", "refresh", this::refresh);
        HBox top = new HBox(12, Ui.brandMark(), Ui.slash(), conn, Ui.slash(), grp, Ui.spacer(), refresh, downloadAll);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(2, 4, 0, 2));

        // ---- sidebar
        Button files = navItem("Files", "file", null);
        files.getStyleClass().add("active");
        Button folder = navItem("Download folder", "folder", () -> ConnectView.settingsDialog(prefs, overlay, () -> {
            updateFolderLabel();
            rows.values().forEach(FileRow::refreshFromDisk);
        }));
        Button leave = navItem("Leave", "log-out", () -> app.showConnect(null));
        VBox nav = new VBox(4, Ui.label("Your session", "nav-section"), Ui.vgap(2), files, folder, leave);

        folderLabel.setStyle("-fx-font-size: 12px;");
        folderLabel.setWrapText(true);
        Button change = Ui.secondary("Change folder", "sliders", () -> ConnectView.settingsDialog(prefs, overlay, () -> {
            updateFolderLabel();
            rows.values().forEach(FileRow::refreshFromDisk);
        }));
        change.setMaxWidth(Double.MAX_VALUE);
        VBox saving = new VBox(8, Ui.label("Saving to", "row-title"), folderLabel, Ui.vgap(2), change);
        saving.getStyleClass().add("side-card");
        saving.setPadding(new Insets(16));
        updateFolderLabel();

        VBox side = new VBox(nav, Ui.spacer(), saving);
        side.getStyleClass().add("sidebar");
        side.setPadding(new Insets(16, 14, 14, 14));
        side.setPrefWidth(264);
        side.setMinWidth(264);
        side.setMaxWidth(264);

        // ---- main
        Page page = new Page(info.groupName(), "", null);
        page.body.getChildren().add(holder);
        // replace the page's (empty) subtitle with a live one
        VBox titles = (VBox) ((HBox) ((VBox) page.root()).getChildren().get(0)).getChildren().get(0);
        titles.getChildren().set(1, subtitle);

        this.root = Ui.windowShell(top, side, page.root());
    }

    private Button navItem(String name, String icon, Runnable action) {
        Button b = new Button();
        b.getStyleClass().add("nav-item");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setFocusTraversable(false);
        HBox row = new HBox(12, Ui.icon(icon, 20), Ui.label(name, "body"));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPrefWidth(206);
        b.setGraphic(row);
        if (action != null) b.setOnAction(e -> action.run());
        return b;
    }

    private void updateFolderLabel() {
        folderLabel.setText(prefs.downloadDir().toString());
    }

    private void applyInfo(PackageInfo newInfo) {
        this.info = newInfo;
        holder.getChildren().clear();

        if (!newInfo.hasPackage()) {
            rows.clear();
            subtitle.setText("Waiting for your assistant to assign a package");
            VBox empty = Ui.emptyState("inbox", "Nothing assigned yet",
                    "Your assistant hasn't assigned a package to " + newInfo.groupName() + " yet. Check back in a moment.",
                    Ui.secondary("Refresh", "refresh", this::refresh));
            empty.getStyleClass().addAll("card", "card-static");
            holder.getChildren().add(empty);
            downloadAll.setDisable(true);
            return;
        }
        long total = newInfo.files().stream().mapToLong(FileInfo::size).sum();
        int n = newInfo.files().size();
        subtitle.setText(newInfo.packageName() + " · " + n + (n == 1 ? " file" : " files") + " · " + Format.size(total));
        if (newInfo.files().isEmpty()) {
            rows.clear();
            VBox empty = Ui.emptyState("file", "This package is empty",
                    "“" + newInfo.packageName() + "” has no files yet.", Ui.secondary("Refresh", "refresh", this::refresh));
            empty.getStyleClass().addAll("card", "card-static");
            holder.getChildren().add(empty);
            downloadAll.setDisable(true);
            return;
        }
        downloadAll.setDisable(false);

        Map<String, FileRow> next = new LinkedHashMap<>();
        for (FileInfo f : newInfo.files()) {
            FileRow existing = rows.get(f.fileId());
            // keep a live row (e.g. mid-download) as long as it is the same file
            FileRow row = existing != null && existing.info.equals(f) ? existing
                    : new FileRow(f, addr, code, prefs::downloadDir, pool, overlay, () -> app.openFolder(prefs.downloadDir()));
            if (existing == row) row.refreshFromDisk();
            next.put(f.fileId(), row);
        }
        for (FileRow old : rows.values()) if (!next.containsValue(old)) old.pause();
        rows.clear();
        rows.putAll(next);

        VBox tray = Ui.inset();
        for (FileRow r : rows.values()) tray.getChildren().add(r.view());
        holder.getChildren().add(Ui.card("Files", "Pause anytime — resume continues from the last saved byte.", null, tray));
    }

    private void refresh() {
        Thread t = new Thread(() -> {
            try {
                PackageInfo fresh = session.refresh();
                Platform.runLater(() -> applyInfo(fresh));
            } catch (WeShareException e) {
                Platform.runLater(() -> {
                    if (e.kind() == WeShareException.Kind.AUTH_FAILED) {
                        app.showConnect(e.getMessage());
                    } else {
                        overlay.toast(e.getMessage(), "error", 5000);
                    }
                });
            }
        }, "weshare-refresh");
        t.setDaemon(true);
        t.start();
    }

    private void downloadAll() {
        for (FileRow r : rows.values()) {
            if (r.state() == FileRow.State.NOT_STARTED || r.state() == FileRow.State.PAUSED || r.state() == FileRow.State.ERROR) {
                r.start();
            }
        }
    }
}
