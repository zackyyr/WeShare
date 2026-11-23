package com.weshare.client;

import com.weshare.client.net.PackageInfo;
import com.weshare.client.net.PackageSession;
import com.weshare.client.net.ServerAddress;
import com.weshare.common.ui.IconPaths;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class ClientApp extends Application {
    private final StackPane content = new StackPane();
    private final Ui.Overlay overlay = new Ui.Overlay();
    private final Prefs prefs = new Prefs();
    private PackageView activePackageView;

    @Override
    public void start(Stage stage) {
        Ui.loadFonts();
        StackPane root = new StackPane(content, overlay);
        Scene scene = new Scene(root, 1180, 780);
        scene.getStylesheets().add(getClass().getResource(IconPaths.STYLESHEET).toExternalForm());
        stage.setScene(scene);
        stage.setTitle("WeShare");
        stage.setMinWidth(900);
        stage.setMinHeight(640);
        stage.setOnCloseRequest(e -> {
            if (activePackageView != null) activePackageView.shutdown();
            Platform.exit();
        });
        showConnect(null);
        stage.setMaximized(true);
        stage.show();
        Platform.runLater(root::requestFocus);
    }

    void showConnect(String notice) {
        if (activePackageView != null) {
            activePackageView.shutdown();
            activePackageView = null;
        }
        ConnectView v = new ConnectView(this, prefs, overlay);
        swap(v.root());
        if (notice != null) overlay.toast(notice, null);
    }

    void showPackage(ServerAddress addr, String code, PackageSession session, PackageInfo info) {
        activePackageView = new PackageView(this, prefs, overlay, addr, code, session, info);
        swap(activePackageView.root());
    }

    void openFolder(java.nio.file.Path dir) {
        try {
            java.nio.file.Files.createDirectories(dir);
        } catch (java.io.IOException ignored) {
        }
        getHostServices().showDocument(dir.toUri().toString());
    }

    private void swap(Node n) {
        content.getChildren().setAll(n);
    }
}
