package com.weshare.admin;

import com.weshare.common.util.Format;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** FR8: live connections and transfers, a throughput chart, and a recent-events feed. */
final class ActivityView {
    private static final DateTimeFormatter HHMMSS = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int SAMPLES = 48;
    private static final double CHART_H = 150;

    private final AdminModel model;
    private final Page page;
    private final VBox liveHolder = new VBox();
    private final VBox feedHolder = new VBox();
    private final List<Runnable> tickers = new ArrayList<>();

    // throughput chart
    private final double[] samples = new double[SAMPLES];
    private final HBox bars = new HBox(3);
    private final Label axisTop = Ui.label("", "chart-axis");
    private final Label axisMid = Ui.label("", "chart-axis");
    private final Label axisBottom = Ui.label("0", "chart-axis");

    ActivityView(AdminModel model, Ui.Overlay overlay) {
        this.model = model;
        this.page = new Page("Activity", "Live connections and downloads on your network.", throttleControl());
        page.body.getChildren().addAll(chartCard(), liveHolder, feedHolder);
        model.activity.addListener((ListChangeListener<AdminModel.GroupActivity>) c -> renderLive());
        model.activityTick.addListener((o, a, b) -> renderLive());
        model.log.addListener((ListChangeListener<AdminModel.LogEntry>) c -> renderFeed());
        model.running.addListener((o, a, b) -> renderLive());
        Timeline t = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), e -> {
            tickers.forEach(Runnable::run);
            sample();
        }));
        t.setCycleCount(Timeline.INDEFINITE);
        t.play();
        renderLive();
        renderFeed();
        renderChart();
    }

    Node root() {
        return page.root();
    }

    // ------------------------------------------------------------------ speed limit (demo helper)

    private Node throttleControl() {
        long[] values = {0, 512, 2048, 10240};
        String[] names = {"Off", "512 KB/s", "2 MB/s", "10 MB/s"};
        Ui.Segmented seg = new Ui.Segmented(names, i -> model.setThrottleKb(values[i]));
        Runnable sync = () -> {
            for (int i = 0; i < values.length; i++) if (values[i] == model.throttleKbPerSec.get()) seg.select(i);
        };
        model.throttleKbPerSec.addListener((o, a, b) -> sync.run());
        sync.run();
        Label l = Ui.label("Demo speed limit", "caption");
        HBox box = new HBox(12, l, seg);
        box.setAlignment(Pos.CENTER_RIGHT);
        Tooltip.install(box, Ui.tip("Limits each download's speed so big files take long enough to interrupt and resume live."));
        return box;
    }

    // ------------------------------------------------------------------ throughput chart

    private Node chartCard() {
        VBox axis = new VBox(axisTop, Ui.spacer(), axisMid, Ui.spacer(), axisBottom);
        axis.setPrefWidth(70);
        axis.setMinWidth(70);
        axis.setPrefHeight(CHART_H);
        axis.setMinHeight(CHART_H);
        axis.setMaxHeight(CHART_H);
        axis.setAlignment(Pos.CENTER_LEFT);

        VBox grid = new VBox(Ui.gridLine(), Ui.spacer(), Ui.gridLine(), Ui.spacer(), Ui.gridLine());
        grid.setMouseTransparent(true);
        bars.setAlignment(Pos.BOTTOM_CENTER);
        bars.setPadding(new Insets(0, 4, 0, 4));
        StackPane plot = new StackPane(grid, bars);
        plot.setMinHeight(CHART_H);
        plot.setPrefHeight(CHART_H);
        plot.setMaxHeight(CHART_H);
        StackPane.setAlignment(bars, Pos.BOTTOM_CENTER);
        HBox.setHgrow(plot, Priority.ALWAYS);

        HBox chart = new HBox(8, axis, plot);
        chart.setAlignment(Pos.TOP_LEFT);
        return Ui.card("Network throughput", "Combined download speed · last " + SAMPLES + " seconds", null, chart);
    }

    private void sample() {
        double sum = 0;
        for (AdminModel.GroupActivity a : model.activity) for (AdminModel.Transfer t : a.transfers) sum += t.speed.get();
        System.arraycopy(samples, 1, samples, 0, SAMPLES - 1);
        samples[SAMPLES - 1] = sum;
        renderChart();
    }

    private static final double[] NICE = {256e3, 512e3, 1e6, 2e6, 5e6, 10e6, 20e6, 50e6, 100e6, 200e6, 500e6, 1e9};

    private void renderChart() {
        double max = 0;
        for (double s : samples) max = Math.max(max, s);
        double scale = NICE[NICE.length - 1];
        for (double n : NICE) if (n >= max) { scale = n; break; }
        axisTop.setText(Format.speed(scale));
        axisMid.setText(Format.speed(scale / 2));
        bars.getChildren().clear();
        for (double s : samples) {
            Region bar = new Region();
            double h = Math.max(4, CHART_H * (s / scale));
            bar.setMinHeight(h);
            bar.setPrefHeight(h);
            bar.setMaxHeight(h);
            bar.getStyleClass().add(s > 0 ? "chart-bar" : "chart-bar-idle");
            HBox.setHgrow(bar, Priority.ALWAYS);
            bar.setMaxWidth(Double.MAX_VALUE);
            bars.getChildren().add(bar);
        }
    }

    // ------------------------------------------------------------------ live connections

    private void renderLive() {
        tickers.removeIf(r -> true);
        liveHolder.getChildren().clear();
        if (model.activity.isEmpty()) {
            String hint = model.running.get()
                    ? "Students connect to " + model.addressText() + " with their group's access code."
                    : "The server is stopped — start it from the top bar.";
            VBox empty = Ui.emptyState("wifi", "Waiting for students to connect…", hint, null);
            empty.getStyleClass().addAll("card", "card-static");
            liveHolder.getChildren().add(empty);
            return;
        }
        VBox rows = Ui.inset();
        for (AdminModel.GroupActivity a : model.activity) rows.getChildren().add(groupRow(a));
        int n = model.activity.size();
        liveHolder.getChildren().add(Ui.card("Connected groups", n + (n == 1 ? " group" : " groups") + " online", null, rows));
    }

    private Node groupRow(AdminModel.GroupActivity a) {
        Label ago = Ui.label("", "caption");
        Runnable upd = () -> ago.setText("Connected " + since(a.connectedSince));
        upd.run();
        tickers.add(upd);

        HBox chip = a.transfers.isEmpty() ? Ui.chip("Idle", null) : Ui.chip("Downloading", "accent");
        VBox titles = new VBox(3, Ui.label(a.groupName.get(), "row-title"), ago);
        HBox head = new HBox(14, Ui.tile("users"), titles, Ui.spacer(), chip);
        head.setAlignment(Pos.CENTER_LEFT);

        VBox row = new VBox(14, head);
        row.getStyleClass().add("row");
        row.setPadding(new Insets(12, 16, 14, 14));
        a.transfers.addListener((ListChangeListener<AdminModel.Transfer>) c -> renderLive());
        for (AdminModel.Transfer t : a.transfers) {
            VBox tr = transferBlock(t);
            VBox.setMargin(tr, new Insets(0, 0, 0, 60));
            row.getChildren().add(tr);
        }
        return row;
    }

    private VBox transferBlock(AdminModel.Transfer t) {
        Ui.Bar bar = new Ui.Bar();
        Label pct = Ui.label("", "row-title");
        Label detail = Ui.label("", "caption");
        Runnable upd = () -> {
            double p = t.total <= 0 ? 1 : (double) t.done.get() / t.total;
            bar.set(p);
            pct.setText(Format.percent(t.done.get(), t.total));
            String spd = t.speed.get() > 0 ? " · " + Format.speed(t.speed.get()) : "";
            detail.setText(Format.size(t.done.get()) + " / " + Format.size(t.total) + spd);
        };
        t.done.addListener((o, a, b) -> upd.run());
        t.speed.addListener((o, a, b) -> upd.run());
        upd.run();
        HBox top = new HBox(8, Ui.icon("download", 16, "icon-accent"), Ui.label(t.fileName, "body"));
        if (t.offset > 0) top.getChildren().add(Ui.chip("Resumed at " + Format.percent(t.offset, t.total), "warning"));
        top.getChildren().addAll(Ui.spacer(), pct);
        top.setAlignment(Pos.CENTER_LEFT);
        return new VBox(8, top, bar, detail);
    }

    // ------------------------------------------------------------------ recent events

    private void renderFeed() {
        feedHolder.getChildren().clear();
        VBox rows = Ui.inset();
        if (model.log.isEmpty()) {
            Label l = Ui.label("Nothing yet. Connections, downloads, resumes and drop-offs show up here.", "caption");
            l.setPadding(new Insets(14, 12, 14, 12));
            rows.getChildren().add(l);
        }
        for (AdminModel.LogEntry e : model.log) {
            String dot = switch (e.kind()) {
                case "done" -> "online";
                case "drop" -> "error";
                case "resume" -> "warning";
                case "disconnect" -> "offline";
                default -> "online";
            };
            HBox row = new HBox(12, Ui.label(HHMMSS.format(e.at()), "caption-faint", "mono"), Ui.dot(dot), Ui.label(e.text(), "body"));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("row");
            row.setPadding(new Insets(10, 16, 10, 16));
            rows.getChildren().add(row);
        }
        feedHolder.getChildren().add(Ui.card("Recent events", "Connections, downloads, resumes and drop-offs", null, rows));
    }

    private static String since(Instant t) {
        long s = java.time.Duration.between(t, Instant.now()).getSeconds();
        if (s < 5) return "just now";
        return Format.duration(s) + " ago";
    }
}
