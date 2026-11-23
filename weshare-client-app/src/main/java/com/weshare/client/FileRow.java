package com.weshare.client;

import com.weshare.client.net.*;
import com.weshare.common.util.Format;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** One file in the package list: owns its download state machine and its own card UI. */
final class FileRow {
    enum State { NOT_STARTED, DOWNLOADING, PAUSED, COMPLETE, ERROR }

    final FileInfo info;
    private final ExecutorService pool;
    private final Supplier<Path> dir;
    private final ServerAddress addr;
    private final String code;
    private final Ui.Overlay overlay;
    private final Runnable openFolder;

    private final ObjectProperty<State> state = new SimpleObjectProperty<>(State.NOT_STARTED);
    private final LongProperty done = new SimpleLongProperty();
    private final DoubleProperty speed = new SimpleDoubleProperty();
    private final StringProperty message = new SimpleStringProperty("");
    private volatile CancelToken token;
    private final AtomicBoolean uiPending = new AtomicBoolean();
    private volatile long latestDone;
    private volatile double latestSpeed;

    private final VBox view = new VBox(12);

    FileRow(FileInfo info, ServerAddress addr, String code, Supplier<Path> dir, ExecutorService pool,
            Ui.Overlay overlay, Runnable openFolder) {
        this.info = info;
        this.addr = addr;
        this.code = code;
        this.dir = dir;
        this.pool = pool;
        this.overlay = overlay;
        this.openFolder = openFolder;
        refreshFromDisk();
        buildView();
    }

    Node view() {
        return view;
    }

    State state() {
        return state.get();
    }

    /** Derives state from what is really on disk (completed file, or a .part whose size is the resume point). */
    void refreshFromDisk() {
        if (state.get() == State.DOWNLOADING) return;
        Path d = dir.get();
        if (LocalFiles.isComplete(d, info)) {
            state.set(State.COMPLETE);
            done.set(info.size());
        } else {
            long part = LocalFiles.partialSize(d, info);
            done.set(Math.min(part, info.size()));
            state.set(part > 0 ? State.PAUSED : State.NOT_STARTED);
        }
        speed.set(0);
        message.set("");
    }

    // ------------------------------------------------------------------ actions

    void start() {
        if (state.get() == State.DOWNLOADING) return;
        boolean resuming = LocalFiles.partialSize(dir.get(), info) > 0;
        CancelToken t = new CancelToken();
        token = t;
        // Show the filled portion immediately: resuming must visibly start where it left off, never at 0.
        done.set(LocalFiles.partialSize(dir.get(), info));
        speed.set(0);
        message.set(resuming ? "Resuming…" : "Connecting…");
        state.set(State.DOWNLOADING);
        Path d = dir.get();
        pool.execute(() -> {
            try {
                Downloader.download(addr, code, info, d, new Downloader.Listener() {
                    @Override
                    public void onProgress(long doneBytes, long total, double bps) {
                        latestDone = doneBytes;
                        latestSpeed = bps;
                        if (uiPending.compareAndSet(false, true)) {
                            Platform.runLater(() -> {
                                uiPending.set(false);
                                if (state.get() == State.DOWNLOADING) {
                                    done.set(latestDone);
                                    speed.set(latestSpeed);
                                    if (message.get().equals("Connecting…") || message.get().equals("Resuming…")) message.set("");
                                }
                            });
                        }
                    }

                    @Override
                    public void onStatus(String m) {
                        Platform.runLater(() -> message.set(m));
                    }
                }, t);
                Platform.runLater(() -> {
                    state.set(State.COMPLETE);
                    done.set(info.size());
                    speed.set(0);
                    message.set("");
                    overlay.toast(info.name() + " downloaded and verified", "success");
                });
            } catch (WeShareException e) {
                Platform.runLater(() -> onFailure(e));
            } catch (RuntimeException e) {
                Platform.runLater(() -> onFailure(new WeShareException(WeShareException.Kind.SERVER_ERROR,
                        "Something went wrong: " + e.getMessage(), e)));
            }
        });
    }

    private void onFailure(WeShareException e) {
        speed.set(0);
        long part = LocalFiles.partialSize(dir.get(), info);
        done.set(Math.min(part, info.size()));
        switch (e.kind()) {
            case CANCELLED -> {
                state.set(part > 0 ? State.PAUSED : State.NOT_STARTED);
                message.set("");
            }
            case CONNECTION_LOST, UNREACHABLE -> {
                state.set(part > 0 ? State.PAUSED : State.ERROR);
                message.set(e.kind() == WeShareException.Kind.UNREACHABLE
                        ? "Can't reach the server — you can resume when it's back" : e.getMessage());
            }
            default -> {
                state.set(State.ERROR);
                message.set(e.getMessage());
            }
        }
    }

    void pause() {
        CancelToken t = token;
        if (t != null) t.cancel();
    }

    // ------------------------------------------------------------------ UI

    private void buildView() {
        view.getStyleClass().add("row");
        view.setPadding(new Insets(12, 16, 14, 14));

        Node fileIcon = Ui.tile("file");
        Label name = Ui.label(info.name(), "row-title");
        Label detail = Ui.label("", "caption");
        VBox titles = new VBox(3, name, detail);
        HBox chip = Ui.chip("", null);

        HBox actions = new HBox(6);
        actions.setAlignment(Pos.CENTER_RIGHT);

        HBox top = new HBox(14, fileIcon, titles, Ui.spacer(), chip, actions);
        top.setAlignment(Pos.CENTER_LEFT);

        Ui.Bar bar = new Ui.Bar();
        Label msg = Ui.label("", "caption");
        msg.setWrapText(true);
        VBox lower = new VBox(8, bar, msg);
        VBox.setMargin(lower, new Insets(0, 0, 0, 60));

        view.getChildren().addAll(top, lower);

        Runnable sync = () -> {
            State s = state.get();
            long d = done.get();
            long total = info.size();
            double p = total <= 0 ? (s == State.COMPLETE ? 1 : 0) : (double) d / total;
            bar.set(p);
            bar.variant(s == State.COMPLETE ? "done" : s == State.PAUSED || s == State.ERROR ? "paused" : null);

            String pct = Format.percent(d, total);
            switch (s) {
                case NOT_STARTED -> Ui.setChip(chip, "Not started", null);
                case DOWNLOADING -> Ui.setChip(chip, "In progress " + pct, "accent");
                case PAUSED -> Ui.setChip(chip, "Paused at " + pct, "warning");
                case COMPLETE -> Ui.setChip(chip, "Complete ✓", "success");
                case ERROR -> Ui.setChip(chip, "Needs attention", "danger");
            }

            String dt;
            switch (s) {
                case DOWNLOADING -> {
                    StringBuilder sb = new StringBuilder(Format.size(d) + " / " + Format.size(total));
                    if (speed.get() > 0) {
                        sb.append(" · ").append(Format.speed(speed.get()));
                        sb.append(" · ").append(Format.duration((long) Math.ceil((total - d) / speed.get()))).append(" left");
                    }
                    dt = sb.toString();
                }
                case PAUSED, ERROR -> dt = d > 0 ? Format.size(d) + " of " + Format.size(total) + " saved" : Format.size(total);
                default -> dt = Format.size(total);
            }
            detail.setText(dt);

            boolean showBar = s == State.DOWNLOADING || ((s == State.PAUSED || s == State.ERROR) && d > 0);
            bar.setVisible(showBar);
            bar.setManaged(showBar);
            String m = message.get();
            msg.setText(m);
            msg.getStyleClass().removeAll("text-warning", "text-danger", "caption-faint");
            if (s == State.ERROR) msg.getStyleClass().add("text-danger");
            else if (s == State.PAUSED) msg.getStyleClass().add("text-warning");
            boolean showMsg = !m.isEmpty();
            msg.setVisible(showMsg);
            msg.setManaged(showMsg);
            lower.setVisible(showBar || showMsg);
            lower.setManaged(showBar || showMsg);

            actions.getChildren().clear();
            switch (s) {
                case NOT_STARTED -> actions.getChildren().add(Ui.primary("Download", "download", this::start));
                case DOWNLOADING -> actions.getChildren().add(Ui.secondary("Pause", "pause", this::pause));
                case PAUSED -> actions.getChildren().add(Ui.primary("Resume", "play", this::start));
                case ERROR -> actions.getChildren().add(Ui.primary("Retry", "refresh", this::start));
                case COMPLETE -> {
                    actions.getChildren().add(Ui.secondary("Show in folder", "folder", openFolder));
                    actions.getChildren().add(Ui.iconButton("refresh", "Download again", this::start));
                }
            }
        };
        state.addListener((o, a, b) -> sync.run());
        done.addListener((o, a, b) -> sync.run());
        speed.addListener((o, a, b) -> sync.run());
        message.addListener((o, a, b) -> sync.run());
        sync.run();
    }
}
