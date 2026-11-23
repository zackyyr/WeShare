package com.weshare.admin;

import com.weshare.common.model.FileBundle;
import com.weshare.common.model.FileEntry;
import com.weshare.common.model.Group;
import com.weshare.common.util.Format;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class PackagesView {
    private final AdminModel model;
    private final Ui.Overlay overlay;
    private final Page page;
    private final Set<String> collapsed = new HashSet<>();

    PackagesView(AdminModel model, Ui.Overlay overlay) {
        this.model = model;
        this.overlay = overlay;
        this.page = new Page("Packages", "Bundle files together, then assign a bundle to one or more groups.",
                Ui.primary("New package", "plus", this::newPackageDialog));
        model.packages.addListener((ListChangeListener<FileBundle>) c -> render());
        model.groups.addListener((ListChangeListener<Group>) c -> render());
        render();
    }

    Node root() {
        return page.root();
    }

    private void render() {
        page.body.getChildren().clear();
        if (model.packages.isEmpty()) {
            VBox empty = Ui.emptyState("package", "No packages yet",
                    "A package is a named set of files — a module, a dataset, a report template. Add files and hand it to a group.",
                    Ui.primary("Create a package", "plus", this::newPackageDialog));
            empty.getStyleClass().addAll("card", "card-static");
            page.body.getChildren().add(empty);
            return;
        }
        for (FileBundle p : model.packages) page.body.getChildren().add(card(p));
    }

    private Node card(FileBundle p) {
        long users = model.groups.stream().filter(g -> p.id().equals(g.packageId())).count();
        boolean open = !collapsed.contains(p.id());

        Button toggle = Ui.iconButton(open ? "chevron-down" : "chevron-right", open ? "Collapse" : "Expand", () -> {
            if (!collapsed.remove(p.id())) collapsed.add(p.id());
            render();
        });
        String meta = p.files().size() + " file" + (p.files().size() == 1 ? "" : "s") + " · " + Format.size(p.totalSize());
        VBox titles = new VBox(3, Ui.label(p.name(), "card-title"), Ui.label(meta, "caption"));
        HBox usedBy = Ui.chip(users == 0 ? "No groups" : users + " group" + (users == 1 ? "" : "s"), users == 0 ? null : "success");
        Button assign = Ui.secondary("Assign to groups", "users", () -> assignDialog(p));
        Button del = Ui.confirmIconButton("trash", "Delete package", "Delete?", () -> {
            int n = model.repo.deletePackage(p.id());
            model.reload();
            overlay.toast("Deleted “" + p.name() + "”" + (n > 0 ? " and unassigned " + n + " group" + (n == 1 ? "" : "s") : ""), null);
        });

        HBox head = new HBox(14, Ui.tile("package"), titles, usedBy, Ui.spacer(), assign, del, toggle);
        head.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(16, head);
        card.getStyleClass().addAll("card", "card-static");
        card.setPadding(new Insets(20, 22, 22, 22));
        if (open) {
            VBox rows = Ui.inset();
            if (p.files().isEmpty()) {
                Label l = Ui.label("No files yet — add some below.", "caption");
                l.setPadding(new Insets(14, 10, 14, 10));
                rows.getChildren().add(l);
            }
            for (FileEntry f : p.files()) rows.getChildren().add(fileRow(p, f));
            card.getChildren().addAll(rows, Ui.wideButton("Add files", "plus", () -> addFiles(p)));
        }
        return card;
    }

    private Node fileRow(FileBundle p, FileEntry f) {
        Label sum = Ui.label(f.checksum().replace("sha256:", "").substring(0, 10), "caption-faint", "mono");
        sum.setTooltip(Ui.tip(f.checksum()));
        Button rm = Ui.confirmIconButton("x", "Remove file", "Remove?", () -> {
            model.repo.removeFile(p.id(), f.id());
            model.reload();
        });
        VBox titles = new VBox(2, Ui.label(f.name(), "row-title"), Ui.label(Format.size(f.size()), "caption"));
        return Ui.row(Ui.tile("file"), titles, Ui.spacer(), sum, rm);
    }

    // ------------------------------------------------------------------ actions

    private void addFiles(FileBundle p) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Add files to “" + p.name() + "”");
        List<File> chosen = fc.showOpenMultipleDialog(page.root().getScene().getWindow());
        if (chosen == null || chosen.isEmpty()) return;

        Ui.ToastHandle toast = overlay.toast("Preparing " + chosen.size() + " file" + (chosen.size() == 1 ? "" : "s") + "…", null, 0);
        Thread t = new Thread(() -> {
            int ok = 0;
            String failure = null;
            for (File f : chosen) {
                try {
                    long size = f.length();
                    toast.update("Copying & checksumming " + f.getName() + "…");
                    model.repo.addFile(p.id(), f.toPath(), bytes -> {
                        if (size > 0 && bytes % (4 * 1024 * 1024) < 256 * 1024) {
                            toast.update("Checksumming " + f.getName() + " — " + (int) (bytes * 100.0 / size) + "%");
                        }
                    });
                    ok++;
                } catch (Exception e) {
                    failure = f.getName() + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                }
            }
            final int added = ok;
            final String fail = failure;
            Platform.runLater(() -> {
                model.reload();
                if (fail != null) toast.finish("Couldn't add " + fail, "error");
                else toast.finish("Added " + added + " file" + (added == 1 ? "" : "s") + " to “" + p.name() + "”", "success");
            });
        }, "weshare-add-files");
        t.setDaemon(true);
        t.start();
    }

    private void newPackageDialog() {
        TextField name = Ui.textField("e.g. Modul 5 + Dataset");
        Label err = Ui.label("", "error-text");
        err.setVisible(false);
        err.setManaged(false);
        Runnable submit = () -> {
            try {
                FileBundle b = model.repo.createPackage(name.getText());
                model.reload();
                overlay.closeModal();
                overlay.toast("Package “" + b.name() + "” created — now add some files", "success");
            } catch (IllegalArgumentException ex) {
                err.setText(ex.getMessage());
                err.setVisible(true);
                err.setManaged(true);
                name.getStyleClass().add("error");
            }
        };
        name.setOnAction(e -> submit.run());
        VBox body = new VBox(8, Ui.label("Package name", "field-label"), name, err);
        overlay.showModal(Ui.dialog("New package", "You can add files right after creating it.", body,
                Ui.ghost("Cancel", null, overlay::closeModal), Ui.primary("Create package", null, submit)));
    }

    private void assignDialog(FileBundle p) {
        VBox list = new VBox(8);
        if (model.groups.isEmpty()) list.getChildren().add(Ui.label("No groups yet — create one in the Groups tab first.", "caption"));
        for (Group g : model.groups) list.getChildren().add(groupRow(p, g));
        overlay.showModal(Ui.dialog("Assign “" + p.name() + "”", "Click a group to toggle. A group has at most one package — assigning replaces its current one.",
                list, Ui.primary("Done", null, overlay::closeModal)));
    }

    private Node groupRow(FileBundle p, Group g) {
        boolean selected = p.id().equals(model.repo.findGroup(g.id()).map(Group::packageId).orElse(null));
        String other = model.repo.findGroup(g.id()).map(Group::packageId).flatMap(model.repo::findPackage)
                .filter(o -> !o.id().equals(p.id())).map(FileBundle::name).orElse(null);
        VBox text = new VBox(2, Ui.label(g.name(), "row-title"),
                Ui.label(selected ? "Assigned" : other != null ? "Currently: " + other : "No package", "caption"));
        HBox r = new HBox(12, Ui.tile("users"), text, Ui.spacer());
        if (selected) r.getChildren().add(Ui.icon("check", 20, "icon-text"));
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().add("select-row");
        if (selected) r.getStyleClass().add("selected");
        r.setOnMouseClicked(e -> {
            model.repo.assignPackage(g.id(), selected ? null : p.id());
            model.reload();
            Node parent = r.getParent();
            if (parent instanceof VBox v) {
                int i = v.getChildren().indexOf(r);
                v.getChildren().set(i, groupRow(p, model.repo.findGroup(g.id()).orElse(g)));
            }
        });
        return r;
    }
}
