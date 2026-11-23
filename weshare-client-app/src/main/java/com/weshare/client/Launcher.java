package com.weshare.client;

import javafx.application.Application;

/** Plain main class so the shaded fat jar can start without a module path. */
public final class Launcher {
    private Launcher() {}

    public static void main(String[] args) {
        Application.launch(ClientApp.class, args);
    }
}
