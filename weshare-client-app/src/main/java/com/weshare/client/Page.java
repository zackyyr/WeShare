package com.weshare.client;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Standard page chrome inside the white panel: big title, gray subtitle, header action, scrolling body. */
final class Page {
    final VBox body = new VBox(18);
    private final VBox root = new VBox();

    Page(String title, String subtitle, Node headerAction) {
        VBox titles = new VBox(6, Ui.label(title, "page-title"), Ui.label(subtitle, "page-subtitle"));
        HBox header = new HBox(16, titles, Ui.spacer());
        if (headerAction != null) header.getChildren().add(headerAction);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(30, 30, 22, 30));

        body.setPadding(new Insets(0, 24, 24, 24));
        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        root.getChildren().addAll(header, scroll);
    }

    Node root() {
        return root;
    }
}
