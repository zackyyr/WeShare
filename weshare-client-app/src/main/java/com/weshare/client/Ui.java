package com.weshare.client;

import com.weshare.common.ui.IconPaths;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/** Small toolkit of styled building blocks (all styling lives in weshare.css). */
public final class Ui {
    private Ui() {}

    /** Registers the bundled Inter faces (Regular/Medium/SemiBold/Bold) so typography is identical everywhere. */
    public static void loadFonts() {
        for (String n : new String[] {"Regular", "Medium", "SemiBold", "Bold"}) {
            loadFont("Inter-" + n);
        }
        loadFont("JetBrainsMono-Regular");
        loadFont("JetBrainsMono-Bold");
    }

    private static void loadFont(String file) {
        try (java.io.InputStream in = Ui.class.getResourceAsStream("/com/weshare/ui/fonts/" + file + ".ttf")) {
            if (in != null) javafx.scene.text.Font.loadFont(in, 14);
        } catch (java.io.IOException ignored) {
            // falls back to the system fonts
        }
    }

    // ------------------------------------------------------------------ icons
    public static Node icon(String name, double size, String... extraStyle) {
        SVGPath p = new SVGPath();
        p.setContent(IconPaths.path(name));
        p.getStyleClass().add("icon");
        p.getStyleClass().addAll(extraStyle);
        double s = size / 24.0;
        p.setScaleX(s);
        p.setScaleY(s);
        StackPane box = new StackPane(new Group(p));
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        box.setMouseTransparent(true);
        return box;
    }

    // ------------------------------------------------------------------ text
    public static Label label(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styles);
        return l;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    public static Region vgap(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        r.setPrefHeight(h);
        return r;
    }

    // ------------------------------------------------------------------ buttons
    private static Button button(String text, String iconName, String variant, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add(variant);
        if (iconName != null) {
            b.setGraphic(icon(iconName, 16));
            b.setGraphicTextGap(8);
        }
        if (action != null) b.setOnAction(e -> action.run());
        return b;
    }

    public static Button primary(String text, String iconName, Runnable action) {
        return button(text, iconName, "btn-primary", action);
    }

    public static Button secondary(String text, String iconName, Runnable action) {
        return button(text, iconName, "btn-secondary", action);
    }

    public static Button ghost(String text, String iconName, Runnable action) {
        return button(text, iconName, "btn-ghost", action);
    }

    public static Button danger(String text, String iconName, Runnable action) {
        return button(text, iconName, "btn-danger", action);
    }

    public static Button iconButton(String iconName, String tooltip, Runnable action) {
        Button b = new Button();
        b.getStyleClass().add("icon-btn");
        b.setGraphic(icon(iconName, 16));
        if (tooltip != null) b.setTooltip(tip(tooltip));
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Tooltip tip(String text) {
        Tooltip t = new Tooltip(text);
        t.setShowDelay(Duration.millis(350));
        return t;
    }

    /**
     * Destructive action with an inline two-step confirm: first click arms the button ("Sure?" in red),
     * a second click within 3 seconds runs the action; otherwise it quietly disarms.
     */
    public static Button confirmButton(String text, String iconName, String armedText, Runnable action) {
        Button b = danger(text, iconName, null);
        wireConfirm(b, text, iconName, armedText, action);
        return b;
    }

    public static Button confirmIconButton(String iconName, String tooltip, String armedText, Runnable action) {
        Button b = new Button();
        b.getStyleClass().addAll("icon-btn", "danger");
        b.setGraphic(icon(iconName, 16));
        b.setTooltip(tip(tooltip));
        wireConfirm(b, null, iconName, armedText, action);
        return b;
    }

    private static void wireConfirm(Button b, String text, String iconName, String armedText, Runnable action) {
        PauseTransition reset = new PauseTransition(Duration.seconds(3));
        Node originalGraphic = b.getGraphic();
        boolean iconOnly = text == null;
        String armedClass = iconOnly ? "armed" : "armed";
        reset.setOnFinished(e -> {
            b.getStyleClass().remove(armedClass);
            b.setText(text);
            b.setGraphic(originalGraphic);
        });
        b.setOnAction(e -> {
            if (b.getStyleClass().contains(armedClass)) {
                reset.stop();
                b.getStyleClass().remove(armedClass);
                b.setText(text);
                b.setGraphic(originalGraphic);
                action.run();
            } else {
                b.getStyleClass().add(armedClass);
                b.setText(armedText);
                b.setGraphic(null);
                reset.playFromStart();
            }
        });
    }

    // ------------------------------------------------------------------ chips, dots
    public static HBox chip(String text, String variant) {
        HBox c = new HBox(new Label(text));
        c.getStyleClass().add("chip");
        if (variant != null) c.getStyleClass().add("chip-" + variant);
        c.setAlignment(Pos.CENTER);
        c.setMaxHeight(Region.USE_PREF_SIZE);
        return c;
    }

    public static void setChip(HBox chip, String text, String variant) {
        ((Label) chip.getChildren().get(0)).setText(text);
        chip.getStyleClass().removeIf(s -> s.startsWith("chip-"));
        if (variant != null) chip.getStyleClass().add("chip-" + variant);
    }

    public static Region dot(String variant) {
        Region d = new Region();
        d.getStyleClass().addAll("dot", "dot-" + variant);
        return d;
    }

    public static void setDot(Region d, String variant) {
        d.getStyleClass().removeIf(s -> s.startsWith("dot-"));
        d.getStyleClass().add("dot-" + variant);
    }

    // ------------------------------------------------------------------ clipboard
    public static void copy(String text) {
        ClipboardContent cc = new ClipboardContent();
        cc.putString(text);
        Clipboard.getSystemClipboard().setContent(cc);
    }

    // ------------------------------------------------------------------ empty state
    public static VBox emptyState(String iconName, String title, String subtitle, Button action) {
        StackPane wrap = new StackPane(icon(iconName, 26, "icon-faint"));
        wrap.getStyleClass().add("empty-icon-wrap");
        wrap.setMaxSize(56, 56);
        Label t = label(title, "empty-title");
        Label s = label(subtitle, "caption");
        s.setWrapText(true);
        s.setMaxWidth(340);
        s.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        VBox box = new VBox(12, wrap, t, s);
        if (action != null) {
            VBox.setMargin(action, new Insets(6, 0, 0, 0));
            box.getChildren().add(action);
        }
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(56, 24, 56, 24));
        return box;
    }

    // ------------------------------------------------------------------ progress bar
    public static final class Bar extends StackPane {
        private final Region fill = new Region();
        private final DoubleProperty progress = new SimpleDoubleProperty(0);

        public Bar() {
            getStyleClass().add("progress-track");
            setAlignment(Pos.CENTER_LEFT);
            fill.getStyleClass().add("progress-fill");
            fill.setMinWidth(0);
            fill.prefWidthProperty().bind(widthProperty().multiply(progress));
            fill.maxWidthProperty().bind(fill.prefWidthProperty());
            getChildren().add(fill);
            setMaxWidth(Double.MAX_VALUE);
        }

        public DoubleProperty progressProperty() {
            return progress;
        }

        public void set(double p) {
            progress.set(Math.max(0, Math.min(1, p)));
        }

        public void variant(String v) {
            fill.getStyleClass().removeAll("done", "paused");
            if (v != null) fill.getStyleClass().add(v);
        }
    }

    // ------------------------------------------------------------------ modal + toast layer
    /** A full-window layer holding at most one modal dialog plus a stack of toasts. */
    public static final class Overlay extends StackPane {
        private final StackPane scrim = new StackPane();
        private final VBox toasts = new VBox(8);
        private boolean dismissable;
        private Runnable onClose;

        public Overlay() {
            setPickOnBounds(false);
            scrim.getStyleClass().add("modal-scrim");
            scrim.setVisible(false);
            scrim.setOnMouseClicked(e -> {
                if (e.getTarget() == scrim && dismissable) closeModal();
            });
            toasts.setAlignment(Pos.BOTTOM_RIGHT);
            toasts.setPickOnBounds(false);
            toasts.setPadding(new Insets(0, 24, 24, 24));
            StackPane.setAlignment(toasts, Pos.BOTTOM_RIGHT);
            toasts.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            getChildren().addAll(scrim, toasts);
            sceneProperty().addListener((o, a, scene) -> {
                if (scene != null) scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
                    if (e.getCode() == KeyCode.ESCAPE && scrim.isVisible() && dismissable) {
                        closeModal();
                        e.consume();
                    }
                });
            });
        }

        public void showModal(Node dialog, boolean dismissable, Runnable onClose) {
            this.dismissable = dismissable;
            this.onClose = onClose;
            scrim.getChildren().setAll(dialog);
            StackPane.setAlignment(dialog, Pos.CENTER);
            scrim.setVisible(true);
            scrim.setOpacity(0);
            FadeTransition ft = new FadeTransition(Duration.millis(140), scrim);
            ft.setToValue(1);
            ft.play();
            Platform.runLater(() -> {
                Node first = dialog.lookup(".text-field");
                if (first != null) first.requestFocus();
            });
        }

        public void showModal(Node dialog) {
            showModal(dialog, true, null);
        }

        public void closeModal() {
            scrim.setVisible(false);
            scrim.getChildren().clear();
            Runnable r = onClose;
            onClose = null;
            if (r != null) r.run();
        }

        public boolean isModalOpen() {
            return scrim.isVisible();
        }

        public ToastHandle toast(String message, String kind) {
            return toast(message, kind, 3800);
        }

        public ToastHandle toast(String message, String kind, double millis) {
            Label l = new Label(message);
            l.getStyleClass().add("body");
            l.setWrapText(true);
            l.setMaxWidth(380);
            HBox t = new HBox(10);
            t.setAlignment(Pos.CENTER_LEFT);
            t.getStyleClass().add("toast");
            if (kind != null) t.getStyleClass().add("toast-" + kind);
            t.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            String ic = "error".equals(kind) ? "alert" : "success".equals(kind) ? "check" : "zap";
            String ics = "error".equals(kind) ? "icon-danger" : "success".equals(kind) ? "icon-success" : "icon-accent";
            t.getChildren().addAll(icon(ic, 16, ics), l);
            ToastHandle h = new ToastHandle(t, l, this);
            toasts.getChildren().add(t);
            t.setOpacity(0);
            FadeTransition in = new FadeTransition(Duration.millis(160), t);
            in.setToValue(1);
            in.play();
            if (millis > 0) h.scheduleDismiss(millis);
            return h;
        }
    }

    public static final class ToastHandle {
        private final HBox node;
        private final Label label;
        private final Overlay overlay;
        private PauseTransition timer;

        ToastHandle(HBox node, Label label, Overlay overlay) {
            this.node = node;
            this.label = label;
            this.overlay = overlay;
        }

        public void update(String text) {
            Platform.runLater(() -> label.setText(text));
        }

        public void finish(String text, String kind) {
            Platform.runLater(() -> {
                label.setText(text);
                node.getStyleClass().removeIf(s -> s.startsWith("toast-"));
                if (kind != null) node.getStyleClass().add("toast-" + kind);
                scheduleDismiss(3200);
            });
        }

        void scheduleDismiss(double millis) {
            if (timer != null) timer.stop();
            timer = new PauseTransition(Duration.millis(millis));
            timer.setOnFinished(e -> {
                FadeTransition out = new FadeTransition(Duration.millis(220), node);
                out.setToValue(0);
                out.setOnFinished(x -> overlay.toasts.getChildren().remove(node));
                out.play();
            });
            timer.play();
        }
    }

    // ------------------------------------------------------------------ dialog frame
    public static VBox dialog(String title, String subtitle, Node body, Node... footerButtons) {
        VBox box = new VBox(16);
        box.getStyleClass().add("modal");
        box.setPadding(new Insets(24));
        box.setMaxSize(460, Region.USE_PREF_SIZE);
        box.setPrefWidth(460);
        Label t = label(title, "modal-title");
        box.getChildren().add(t);
        if (subtitle != null) {
            Label s = label(subtitle, "caption");
            s.setWrapText(true);
            box.getChildren().add(s);
        }
        if (body != null) box.getChildren().add(body);
        if (footerButtons.length > 0) {
            HBox f = new HBox(8, footerButtons);
            f.setAlignment(Pos.CENTER_RIGHT);
            box.getChildren().add(f);
        }
        return box;
    }

    public static TextField textField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        return tf;
    }

    // ------------------------------------------------------------------ window shell (full-window console)
    /** Full-window console: top bar, optional sidebar panel, white main panel on a soft gray canvas. */
    public static StackPane windowShell(Node topbar, Node sidebar, Node main) {
        Region glass = new Region();
        glass.getStyleClass().add("window-glass");

        StackPane mainPanel = new StackPane(main);
        mainPanel.getStyleClass().add("main-panel");
        clipRounded(mainPanel, 24);
        HBox.setHgrow(mainPanel, Priority.ALWAYS);

        HBox body = new HBox(12);
        if (sidebar != null) body.getChildren().add(sidebar);
        body.getChildren().add(mainPanel);
        VBox.setVgrow(body, Priority.ALWAYS);

        VBox win = new VBox(14, topbar, body);
        win.setPadding(new Insets(16));
        return new StackPane(glass, win);
    }

    public static void clipRounded(Region r, double radius) {
        javafx.scene.shape.Rectangle c = new javafx.scene.shape.Rectangle();
        c.setArcWidth(radius * 2);
        c.setArcHeight(radius * 2);
        c.widthProperty().bind(r.widthProperty());
        c.heightProperty().bind(r.heightProperty());
        r.setClip(c);
    }

    public static HBox pill(Node... children) {
        HBox p = new HBox(10, children);
        p.getStyleClass().add("pill");
        p.setAlignment(Pos.CENTER_LEFT);
        p.setMaxHeight(Region.USE_PREF_SIZE);
        return p;
    }

    public static Label slash() {
        return label("/", "slash");
    }

    public static StackPane brandMark() {
        StackPane mark = new StackPane(icon("download", 22, "icon-white"));
        mark.getStyleClass().add("brand-mark");
        mark.setMaxSize(44, 44);
        return mark;
    }

    /** White rounded square holding an outline icon (the reference's list-row tiles). */
    public static StackPane tile(String iconName) {
        StackPane t = new StackPane(icon(iconName, 20));
        t.getStyleClass().add("tile");
        return t;
    }

    /** Light-gray full-width pill button, like the reference's "Manage". */
    public static Button wideButton(String text, String iconName, Runnable action) {
        Button b = secondary(text, iconName, action);
        b.getStyleClass().add("btn-wide");
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    /** White card with a bold title, optional subtitle and header action; content stacked below. */
    public static VBox card(String title, String subtitle, Node headerRight, Node... content) {
        VBox titles = new VBox(3, label(title, "card-title"));
        if (subtitle != null) titles.getChildren().add(label(subtitle, "caption"));
        HBox head = new HBox(12, titles, spacer());
        if (headerRight != null) head.getChildren().add(headerRight);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(16, head);
        card.getChildren().addAll(content);
        card.getStyleClass().addAll("card", "card-static");
        card.setPadding(new Insets(22));
        return card;
    }

    public static Region gridLine() {
        Region r = new Region();
        r.getStyleClass().add("chart-grid");
        return r;
    }

    /** Light-gray tray holding white rows. */
    public static VBox inset(Node... rows) {
        VBox v = new VBox(8, rows);
        v.getStyleClass().add("inset");
        v.setPadding(new Insets(8));
        return v;
    }

    public static HBox row(Node... children) {
        HBox r = new HBox(14, children);
        r.getStyleClass().add("row");
        r.setAlignment(Pos.CENTER_LEFT);
        r.setPadding(new Insets(12, 16, 12, 14));
        return r;
    }

    /** Pill-shaped segmented control with a white selected thumb. */
    public static final class Segmented extends HBox {
        private final java.util.List<HBox> items = new java.util.ArrayList<>();

        public Segmented(String[] names, java.util.function.IntConsumer onSelect) {
            super(2);
            getStyleClass().add("segmented");
            setAlignment(Pos.CENTER);
            setMaxHeight(Region.USE_PREF_SIZE);
            for (int i = 0; i < names.length; i++) {
                int idx = i;
                HBox item = new HBox(new Label(names[i]));
                item.getStyleClass().add("seg-item");
                item.setAlignment(Pos.CENTER);
                item.setOnMouseClicked(e -> onSelect.accept(idx));
                items.add(item);
                getChildren().add(item);
            }
        }

        public void select(int index) {
            for (int i = 0; i < items.size(); i++) {
                items.get(i).getStyleClass().remove("selected");
                if (i == index) items.get(i).getStyleClass().add("selected");
            }
        }
    }
}
