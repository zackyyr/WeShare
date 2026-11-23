package com.weshare.client;

import com.weshare.client.net.*;
import com.weshare.common.util.Ids;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;

import java.nio.file.Path;

/** First screen: server address + the hero access-code input. Errors stay inline and calm. */
final class ConnectView {
    private final Node root;

    ConnectView(ClientApp app, Prefs prefs, Ui.Overlay overlay) {
        // --- top bar: logo / not connected ... settings
        HBox status = Ui.pill(Ui.dot("offline"), Ui.label("Not connected", "body"));
        status.setPadding(new Insets(9, 18, 9, 16));
        Button folder = Ui.secondary("Download folder", "sliders", () -> settingsDialog(prefs, overlay, null));
        HBox top = new HBox(12, Ui.brandMark(), Ui.slash(), status, Ui.spacer(), folder);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(2, 4, 0, 2));

        // --- heading
        Label title = Ui.label("Get your lab files", "display");
        Label sub = Ui.label("Enter the server address and your group's access code.", "page-subtitle");
        sub.setWrapText(true);
        sub.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        VBox head = new VBox(8, title, sub);
        head.setAlignment(Pos.CENTER);

        // --- fields
        TextField server = Ui.textField("192.168.1.42:5050");
        server.setText(prefs.lastServer());
        server.getStyleClass().add("mono");
        Label serverErr = errorLabel();

        TextField code = Ui.textField("ACCESS CODE");
        code.getStyleClass().add("code-input");
        code.setTextFormatter(new TextFormatter<String>(c -> {
            String t = Ids.normalizeCode(c.getControlNewText());
            if (t.length() > 8) t = t.substring(0, 8);
            if (t.equals(c.getControlNewText())) return c;
            c.setText(t);
            c.setRange(0, c.getControlText().length());
            c.selectRange(t.length(), t.length());
            return c;
        }));
        Label codeErr = errorLabel();

        Button connect = Ui.primary("Connect", "arrow-right", null);
        connect.getStyleClass().add("btn-lg");
        connect.setMaxWidth(Double.MAX_VALUE);
        connect.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);

        Runnable clearErrors = () -> {
            hide(serverErr);
            hide(codeErr);
            server.getStyleClass().remove("error");
            code.getStyleClass().remove("error");
        };
        server.textProperty().addListener((o, a, b) -> clearErrors.run());
        code.textProperty().addListener((o, a, b) -> clearErrors.run());

        Runnable submit = () -> {
            clearErrors.run();
            ServerAddress addr;
            try {
                addr = ServerAddress.parse(server.getText());
            } catch (IllegalArgumentException ex) {
                show(serverErr, ex.getMessage());
                server.getStyleClass().add("error");
                server.requestFocus();
                return;
            }
            String c = Ids.normalizeCode(code.getText());
            if (c.length() < 4) {
                show(codeErr, "Enter the access code your assistant gave your group.");
                code.getStyleClass().add("error");
                code.requestFocus();
                return;
            }
            connect.setDisable(true);
            connect.setText("Connecting…");
            connect.setGraphic(null);
            Thread t = new Thread(() -> {
                try {
                    PackageSession session = PackageSession.open(addr, c);
                    PackageInfo info;
                    try {
                        info = session.refresh();
                    } catch (WeShareException e) {
                        session.close();
                        throw e;
                    }
                    Platform.runLater(() -> {
                        prefs.setLastServer(server.getText().trim());
                        app.showPackage(addr, c, session, info);
                    });
                } catch (WeShareException e) {
                    Platform.runLater(() -> {
                        connect.setDisable(false);
                        connect.setText("Connect");
                        connect.setGraphic(Ui.icon("arrow-right", 16));
                        if (e.kind() == WeShareException.Kind.AUTH_FAILED) {
                            show(codeErr, e.getMessage());
                            code.getStyleClass().add("error");
                            code.requestFocus();
                            code.selectAll();
                        } else {
                            show(serverErr, e.getMessage());
                            server.getStyleClass().add("error");
                        }
                    });
                }
            }, "weshare-connect");
            t.setDaemon(true);
            t.start();
        };
        connect.setOnAction(e -> submit.run());
        server.setOnAction(e -> code.requestFocus());
        code.setOnAction(e -> submit.run());

        VBox serverBox = new VBox(8, Ui.label("Server address", "field-label"), server, serverErr);
        VBox codeBox = new VBox(8, Ui.label("Access code", "field-label"), code, codeErr);
        VBox trayContent = new VBox(18, serverBox, codeBox);
        VBox tray = Ui.inset(trayContent);
        tray.setPadding(new Insets(20));
        Label hint = Ui.label("Codes are 8 characters — letters and numbers, no 0/O/1/I.", "caption-faint");
        hint.setWrapText(true);

        VBox card = new VBox(16, tray, connect, hint);
        card.getStyleClass().addAll("card", "card-static");
        card.setPadding(new Insets(20));
        card.setMaxWidth(480);
        card.setMinWidth(480);

        VBox center = new VBox(28, head, card);
        center.setAlignment(Pos.CENTER);
        center.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        StackPane main = new StackPane(center);
        this.root = Ui.windowShell(top, null, main);
        Platform.runLater(() -> (prefs.lastServer().isBlank() ? server : code).requestFocus());
    }

    static void settingsDialog(Prefs prefs, Ui.Overlay overlay, Runnable onChanged) {
        Label path = Ui.label(prefs.downloadDir().toString(), "code-text");
        path.setStyle("-fx-font-size: 13px;");
        path.setWrapText(true);
        HBox box = new HBox(14, Ui.tile("folder"), path);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("inset");
        box.setPadding(new Insets(12, 16, 12, 12));
        Button choose = Ui.secondary("Choose folder…", "folder", () -> {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle("Where should WeShare save your downloads?");
            Path cur = prefs.downloadDir();
            if (java.nio.file.Files.isDirectory(cur)) dc.setInitialDirectory(cur.toFile());
            var f = dc.showDialog(box.getScene().getWindow());
            if (f != null) {
                prefs.setDownloadDir(f.toPath());
                path.setText(f.getAbsolutePath());
                if (onChanged != null) onChanged.run();
            }
        });
        overlay.showModal(Ui.dialog("Download folder", "Finished files and partial downloads (.part) live here — resume works from this folder.",
                box, choose, Ui.primary("Done", null, overlay::closeModal)));
    }

    private static Label errorLabel() {
        Label l = Ui.label("", "error-text");
        l.setWrapText(true);
        hide(l);
        return l;
    }

    private static void show(Label l, String text) {
        l.setText(text);
        l.setVisible(true);
        l.setManaged(true);
    }

    private static void hide(Label l) {
        l.setVisible(false);
        l.setManaged(false);
    }

    Node root() {
        return root;
    }
}
