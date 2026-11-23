package com.weshare.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Tiny local preferences file (~/.weshare/client-prefs.json). Failures are non-fatal by design. */
final class Prefs {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Data {
        String downloadDir;
        String lastServer;
    }

    private final Path file;
    private Data data = new Data();

    Prefs() {
        this(Path.of(System.getProperty("user.home"), ".weshare", "client-prefs.json"));
    }

    Prefs(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) {
                Data d = GSON.fromJson(Files.readString(file), Data.class);
                if (d != null) data = d;
            }
        } catch (IOException | RuntimeException ignored) {
            // corrupt prefs: fall back to defaults
        }
    }

    Path downloadDir() {
        if (data.downloadDir != null && !data.downloadDir.isBlank()) return Path.of(data.downloadDir);
        return Path.of(System.getProperty("user.home"), "WeShareDownloads");
    }

    void setDownloadDir(Path p) {
        data.downloadDir = p.toString();
        save();
    }

    String lastServer() {
        return data.lastServer == null ? "" : data.lastServer;
    }

    void setLastServer(String s) {
        data.lastServer = s;
        save();
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(data));
        } catch (IOException ignored) {
        }
    }
}
