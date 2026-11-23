package com.weshare.admin;

import com.weshare.common.ui.IconPaths;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AdminApp extends Application {
    private AdminModel model;
    private TopBar topBar;
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final StackPane content = new StackPane();
    private final Map<String, Node> views = new LinkedHashMap<>();

    @Override
    public void start(Stage stage) {
        String dataDir = System.getProperty("weshare.data", "data");
        List<String> raw = getParameters().getRaw();
        Integer portArg = null;
        for (int i = 0; i < raw.size() - 1; i++) {
            if (raw.get(i).equals("--data")) dataDir = raw.get(i + 1);
            if (raw.get(i).equals("--port")) {
                try {
                    portArg = Integer.parseInt(raw.get(i + 1));
                } catch (NumberFormatException ignored) {
                }
            }
        }

        try {
            model = new AdminModel(Path.of(dataDir));
        } catch (RuntimeException e) {
            // Corrupt/unreadable config: tell the human rather than dying silently.
            Label l = new Label("WeShare can't start:\n" + e.getMessage() + "\n\nData folder: " + Path.of(dataDir).toAbsolutePath());
            l.setWrapText(true);
            l.setPadding(new Insets(24));
            Scene s = new Scene(new StackPane(l), 520, 200);
            s.getStylesheets().add(getClass().getResource(IconPaths.STYLESHEET).toExternalForm());
            stage.setScene(s);
            stage.setTitle("WeShare Admin");
            stage.setMaximized(true);
        stage.show();
            return;
        }

        if (portArg != null) model.port.set(portArg);
        Ui.loadFonts();
        Ui.Overlay overlay = new Ui.Overlay();
        topBar = new TopBar(model, overlay);

        views.put("Groups", new GroupsView(model, overlay).root());
        views.put("Packages", new PackagesView(model, overlay).root());
        views.put("Activity", new ActivityView(model, overlay).root());

        StackPane shell = Ui.windowShell(topBar.root(), buildSidebar(overlay), content);
        navigate("Groups");

        StackPane root = new StackPane(shell, overlay);
        Scene scene = new Scene(root, 1320, 820);
        scene.getStylesheets().add(getClass().getResource(IconPaths.STYLESHEET).toExternalForm());
        stage.setScene(scene);
        stage.setTitle("WeShare — Assistant");
        stage.setMinWidth(1040);
        stage.setMinHeight(660);
        stage.setOnCloseRequest(e -> {
            model.shutdown();
            Platform.exit();
        });
        stage.show();
        Platform.runLater(root::requestFocus); // no stray focus ring on the first button

        // Start serving right away: the Asisten expects it to just work.
        try {
            model.startServer();
        } catch (Exception e) {
            overlay.toast("Couldn't start the server on port " + model.port.get() + ": " + e.getMessage()
                    + ". Pick another port and press Start.", "error", 8000);
        }
    }

    private Node buildSidebar(Ui.Overlay overlay) {
        VBox nav = new VBox(4, Ui.label("Console", "nav-section"), Ui.vgap(2));
        nav.getChildren().add(navItem("Groups", "users", null));
        nav.getChildren().add(navItem("Packages", "package", null));
        nav.getChildren().add(navItem("Activity", "activity", model.activity));

        // "Share this address" card (stands in for the reference's promo card)
        Label addr = Ui.label("", "code-text");
        Runnable upd = () -> addr.setText(model.running.get() ? model.addressText() : "Server stopped");
        model.running.addListener((o, a, b) -> upd.run());
        model.port.addListener((o, a, b) -> upd.run());
        model.lanAddress.addListener((o, a, b) -> upd.run());
        upd.run();
        Button copy = Ui.secondary("Copy address", "copy", () -> {
            Ui.copy(model.addressText());
            overlay.toast("Copied " + model.addressText(), "success", 2000);
        });
        copy.setMaxWidth(Double.MAX_VALUE);
        copy.disableProperty().bind(model.running.not());
        VBox share = new VBox(8, Ui.label("Share this address", "row-title"),
                Ui.label("Students type it into their WeShare app.", "caption"), addr, Ui.vgap(2), copy);
        ((Label) share.getChildren().get(1)).setWrapText(true);
        share.getStyleClass().add("side-card");
        share.setPadding(new Insets(16));

        VBox side = new VBox(nav, Ui.spacer(), share);
        side.getStyleClass().add("sidebar");
        side.setPadding(new Insets(16, 14, 14, 14));
        side.setPrefWidth(264);
        side.setMinWidth(264);
        side.setMaxWidth(264);
        return side;
    }

    private Node navItem(String name, String icon, javafx.collections.ObservableList<?> badgeSource) {
        Button b = new Button();
        b.getStyleClass().add("nav-item");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setFocusTraversable(false);
        HBox row = new HBox(12, Ui.icon(icon, 20), Ui.label(name, "body"));
        row.setAlignment(Pos.CENTER_LEFT);
        if (badgeSource != null) {
            Label n = new Label();
            HBox badge = new HBox(n);
            badge.getStyleClass().add("nav-badge");
            badge.setAlignment(Pos.CENTER);
            Runnable upd = () -> {
                n.setText(String.valueOf(badgeSource.size()));
                badge.setVisible(!badgeSource.isEmpty());
                badge.setManaged(!badgeSource.isEmpty());
            };
            badgeSource.addListener((javafx.collections.ListChangeListener<Object>) c -> upd.run());
            upd.run();
            row.getChildren().addAll(Ui.spacer(), badge);
        }
        b.setGraphic(row);
        row.setPrefWidth(206);
        b.setOnAction(e -> navigate(name));
        navButtons.put(name, b);
        return b;
    }

    private void navigate(String name) {
        content.getChildren().setAll(views.get(name));
        topBar.setPage(name);
        navButtons.forEach((k, v) -> {
            v.getStyleClass().remove("active");
            if (k.equals(name)) v.getStyleClass().add("active");
        });
    }
}
