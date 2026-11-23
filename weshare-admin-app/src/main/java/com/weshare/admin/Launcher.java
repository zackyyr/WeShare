package com.weshare.admin;

import javafx.application.Application;

/** Plain main class (not an Application subclass) so the shaded fat jar can start without a module path. */
public final class Launcher {
    private Launcher() {}

    public static void main(String[] args) {
        Application.launch(AdminApp.class, args);
    }
}
