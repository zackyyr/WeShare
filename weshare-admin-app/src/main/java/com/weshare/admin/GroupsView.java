package com.weshare.admin;

import com.weshare.common.model.FileBundle;
import com.weshare.common.model.Group;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class GroupsView {
    private final AdminModel model;
    private final Ui.Overlay overlay;
    private final Page page;
    private final Map<String, Runnable> statusUpdaters = new HashMap<>();

    GroupsView(AdminModel model, Ui.Overlay overlay) {
        this.model = model;
        this.overlay = overlay;
        this.page = new Page("Groups", "Each group gets its own access code and sees only the package you assign.",
                Ui.primary("New group", "plus", this::newGroupDialog));
        model.groups.addListener((ListChangeListener<Group>) c -> render());
        model.packages.addListener((ListChangeListener<FileBundle>) c -> render());
        model.activityTick.addListener((o, a, b) -> statusUpdaters.values().forEach(Runnable::run));
        render();
    }

    Node root() {
        return page.root();
    }

    private void render() {
        statusUpdaters.clear();
        page.body.getChildren().clear();
        if (model.groups.isEmpty()) {
            VBox empty = Ui.emptyState("users", "No groups yet",
                    "Create a group for each team in your lab session. Each one gets an access code to hand out.",
                    Ui.primary("Create your first group", "plus", this::newGroupDialog));
            empty.getStyleClass().addAll("card", "card-static");
            page.body.getChildren().add(empty);
            return;
        }
        VBox rows = Ui.inset();
        for (Group g : model.groups) rows.getChildren().add(row(g));
        int n = model.groups.size();
        long online = model.groups.stream().filter(g -> model.activityOf(g.id()) != null).count();
        page.body.getChildren().add(Ui.card("Access groups", n + (n == 1 ? " group" : " groups") + " · " + online + " online",
                null, rows));
    }

    private Node row(Group g) {
        // --- identity + live status
        Region dot = Ui.dot("offline");
        Label status = Ui.label("", "caption");
        HBox statusLine = new HBox(7, dot, status);
        statusLine.setAlignment(Pos.CENTER_LEFT);
        VBox ident = new VBox(3, Ui.label(g.name(), "row-title"), statusLine);
        ident.setMinWidth(130);
        ident.setPrefWidth(160);

        Runnable updateStatus = () -> {
            AdminModel.GroupActivity a = model.activityOf(g.id());
            if (a == null) {
                Ui.setDot(dot, "offline");
                status.setText("Offline");
            } else if (!a.transfers.isEmpty()) {
                Ui.setDot(dot, "online");
                status.setText("Downloading " + a.transfers.get(0).fileName);
            } else {
                Ui.setDot(dot, "online");
                status.setText("Online · idle");
            }
        };
        statusUpdaters.put(g.id(), updateStatus);
        updateStatus.run();

        // --- access code
        Label code = Ui.label(g.accessCode(), "code-text");
        Button copy = Ui.iconButton("copy", "Copy code", () -> {
            Ui.copy(g.accessCode());
            overlay.toast("Copied " + g.accessCode(), "success", 1800);
        });
        HBox codeBox = new HBox(6, code, copy);
        codeBox.getStyleClass().add("code-box");
        codeBox.setAlignment(Pos.CENTER_LEFT);
        codeBox.setMaxHeight(Region.USE_PREF_SIZE);
        codeBox.setMinWidth(156);
        codeBox.setPrefWidth(156);
        codeBox.setMaxWidth(156);

        // --- package
        Optional<FileBundle> pkg = model.packageOf(g);
        HBox pkgChip = pkg.isPresent() ? Ui.chip(pkg.get().name(), "accent") : Ui.chip("Not assigned", null);
        Button change = Ui.secondary(pkg.isPresent() ? "Change" : "Assign", null, () -> assignDialog(g));
        HBox chipSlot = new HBox(pkgChip);
        chipSlot.setAlignment(Pos.CENTER_RIGHT);
        chipSlot.setMinWidth(150);
        chipSlot.setPrefWidth(150);
        HBox pkgBox = new HBox(8, chipSlot, change);
        pkgBox.setAlignment(Pos.CENTER_RIGHT);
        change.setMinWidth(Region.USE_PREF_SIZE);
        pkgBox.setMinWidth(Region.USE_PREF_SIZE);

        // --- actions
        Button regen = Ui.confirmIconButton("refresh", "Regenerate code", "Regenerate?", () -> {
            Group updated = model.repo.regenerateCode(g.id());
            model.reload();
            overlay.toast("New code for " + g.name() + ": " + updated.accessCode()
                    + ". The old one stops working immediately.", "success", 5000);
        });
        Button del = Ui.confirmIconButton("trash", "Delete group", "Delete?", () -> {
            model.repo.deleteGroup(g.id());
            model.reload();
            overlay.toast("Deleted " + g.name(), null);
        });
        HBox actions = new HBox(2, regen, del);
        actions.setAlignment(Pos.CENTER_RIGHT);

        return Ui.row(Ui.tile("users"), ident, Ui.spacer(), codeBox, pkgBox, actions);
    }

    private void newGroupDialog() {
        TextField name = Ui.textField("e.g. Kelompok " + (model.groups.size() + 1));
        Label err = Ui.label("", "error-text");
        err.setVisible(false);
        err.setManaged(false);
        Runnable submit = () -> {
            String n = name.getText() == null || name.getText().isBlank() ? "Kelompok " + (model.groups.size() + 1) : name.getText();
            try {
                Group g = model.repo.createGroup(n);
                model.reload();
                overlay.closeModal();
                overlay.toast(g.name() + " created — code " + g.accessCode(), "success");
            } catch (IllegalArgumentException ex) {
                err.setText(ex.getMessage());
                err.setVisible(true);
                err.setManaged(true);
                name.getStyleClass().add("error");
            }
        };
        name.setOnAction(e -> submit.run());
        VBox body = new VBox(8, Ui.label("Group name", "field-label"), name, err);
        overlay.showModal(Ui.dialog("New group", "A unique access code is generated automatically.", body,
                Ui.ghost("Cancel", null, overlay::closeModal), Ui.primary("Create group", null, submit)));
    }

    private void assignDialog(Group g) {
        VBox list = new VBox(8);
        if (model.packages.isEmpty()) {
            list.getChildren().add(Ui.label("No packages yet — create one in the Packages tab first.", "caption"));
        }
        for (FileBundle p : model.packages) {
            boolean selected = p.id().equals(g.packageId());
            HBox r = new HBox(12, Ui.tile("package"),
                    new VBox(2, Ui.label(p.name(), "row-title"),
                            Ui.label(p.files().size() + " file" + (p.files().size() == 1 ? "" : "s"), "caption")),
                    Ui.spacer());
            if (selected) r.getChildren().add(Ui.icon("check", 20, "icon-text"));
            r.setAlignment(Pos.CENTER_LEFT);
            r.getStyleClass().add("select-row");
            if (selected) r.getStyleClass().add("selected");
            r.setOnMouseClicked(e -> {
                model.repo.assignPackage(g.id(), p.id());
                model.reload();
                overlay.closeModal();
                overlay.toast(g.name() + " now sees “" + p.name() + "”", "success");
            });
            list.getChildren().add(r);
        }
        Button unassign = Ui.ghost("Unassign", null, () -> {
            model.repo.assignPackage(g.id(), null);
            model.reload();
            overlay.closeModal();
        });
        unassign.setDisable(g.packageId() == null);
        overlay.showModal(Ui.dialog("Assign package to " + g.name(), "Students in this group will only see this package.", list,
                unassign, Ui.secondary("Close", null, overlay::closeModal)));
    }
}
