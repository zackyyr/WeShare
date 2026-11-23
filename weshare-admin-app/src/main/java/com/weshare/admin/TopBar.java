package com.weshare.admin;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/** Breadcrumb-style top bar: logo / server status pill / current page ... port + start/stop. */
final class TopBar {
    private final HBox root = new HBox(12);
    private final Label page = new Label();

    TopBar(AdminModel model, Ui.Overlay overlay) {
        root.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(2, 4, 0, 2));

        Region dot = Ui.dot("offline");
        Label status = new Label();
        Button copy = Ui.iconButton("copy", "Copy address for students", () -> {
            Ui.copy(model.addressText());
            overlay.toast("Copied " + model.addressText() + " — students type this into their app", "success");
        });
        copy.disableProperty().bind(model.running.not());
        HBox statusPill = Ui.pill(dot, status, copy);
        statusPill.setSpacing(10);

        Runnable refresh = () -> {
            boolean on = model.running.get();
            Ui.setDot(dot, on ? "online" : "offline");
            status.setText(on ? "Running on " + model.addressText() : "Server stopped");
        };
        model.running.addListener((o, a, b) -> refresh.run());
        model.port.addListener((o, a, b) -> refresh.run());
        model.lanAddress.addListener((o, a, b) -> refresh.run());
        refresh.run();

        HBox pagePill = Ui.pill(page);
        pagePill.setPadding(new Insets(9, 18, 9, 18));

        // right side: port + start/stop
        TextField portField = new TextField(String.valueOf(model.port.get()));
        portField.setPrefWidth(76);
        portField.getStyleClass().add("mono");
        portField.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,5}") ? c : null));
        portField.disableProperty().bind(model.running);
        model.port.addListener((o, a, b) -> portField.setText(String.valueOf(b)));
        HBox portPill = Ui.pill(new Label("Port"), portField);
        portPill.setPadding(new Insets(6, 8, 6, 18));

        Button toggle = new Button();
        Runnable styleToggle = () -> {
            boolean on = model.running.get();
            toggle.setText(on ? "Stop server" : "Start server");
            toggle.setGraphic(Ui.icon("power", 16));
            toggle.setGraphicTextGap(8);
            toggle.getStyleClass().removeAll("btn-secondary", "btn-primary");
            toggle.getStyleClass().add(on ? "btn-secondary" : "btn-primary");
        };
        model.running.addListener((o, a, b) -> styleToggle.run());
        styleToggle.run();
        toggle.setOnAction(e -> {
            if (model.running.get()) {
                model.stopServer();
                overlay.toast("Server stopped. Connected students were disconnected — they can resume when it's back.", null);
            } else {
                try {
                    String p = portField.getText().isBlank() ? "0" : portField.getText();
                    int port = Integer.parseInt(p);
                    if (port > 65535) throw new IllegalArgumentException("Port must be 0–65535");
                    model.port.set(port);
                    model.startServer();
                } catch (Exception ex) {
                    overlay.toast("Couldn't start the server: " + friendly(ex), "error", 6000);
                }
            }
        });

        root.getChildren().addAll(Ui.brandMark(), Ui.slash(), statusPill, Ui.slash(), pagePill,
                Ui.spacer(), portPill, toggle);
    }

    void setPage(String name) {
        page.setText(name);
    }

    private static String friendly(Exception e) {
        if (e instanceof java.net.BindException) return "that port is already in use.";
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }

    Node root() {
        return root;
    }
}
