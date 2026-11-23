package com.weshare.common.ui;

import java.util.Map;

/** Stroke-style 24x24 SVG path data (Feather-like) shared by both JavaFX apps. */
public final class IconPaths {
    public static final String STYLESHEET = "/com/weshare/ui/weshare.css";

    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("users", "M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M23 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75"),
            Map.entry("package", "M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z M3.27 6.96L12 12.01l8.73-5.05 M12 22.08V12"),
            Map.entry("activity", "M22 12h-4l-3 9L9 3l-3 9H2"),
            Map.entry("copy", "M20 9h-9a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2v-9a2 2 0 0 0-2-2z M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"),
            Map.entry("refresh", "M23 4v6h-6 M1 20v-6h6 M3.51 9a9 9 0 0 1 14.85-3.36L23 10 M1 14l4.64 4.36A9 9 0 0 0 20.49 15"),
            Map.entry("trash", "M3 6h18 M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"),
            Map.entry("plus", "M12 5v14 M5 12h14"),
            Map.entry("download", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5 M12 15V3"),
            Map.entry("pause", "M6 4h4v16H6z M14 4h4v16h-4z"),
            Map.entry("play", "M5 3l14 9-14 9V3z"),
            Map.entry("check", "M20 6L9 17l-5-5"),
            Map.entry("sliders", "M4 21v-7 M4 10V3 M12 21v-9 M12 8V3 M20 21v-5 M20 12V3 M1 14h6 M9 8h6 M17 16h6"),
            Map.entry("folder", "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"),
            Map.entry("file", "M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z M13 2v7h7"),
            Map.entry("x", "M18 6L6 18 M6 6l12 12"),
            Map.entry("power", "M18.36 6.64a9 9 0 1 1-12.73 0 M12 2v10"),
            Map.entry("alert", "M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z M12 9v4 M12 17h.01"),
            Map.entry("arrow-right", "M5 12h14 M12 5l7 7-7 7"),
            Map.entry("arrow-left", "M19 12H5 M12 19l-7-7 7-7"),
            Map.entry("chevron-down", "M6 9l6 6 6-6"),
            Map.entry("chevron-right", "M9 18l6-6-6-6"),
            Map.entry("link", "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71 M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"),
            Map.entry("wifi", "M5 12.55a11 11 0 0 1 14.08 0 M1.42 9a16 16 0 0 1 21.16 0 M8.53 16.11a6 6 0 0 1 6.95 0 M12 20h.01"),
            Map.entry("inbox", "M22 12h-6l-2 3h-4l-2-3H2 M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"),
            Map.entry("log-out", "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9"),
            Map.entry("external", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6 M15 3h6v6 M10 14L21 3"),
            Map.entry("zap", "M13 2L3 14h9l-1 8 10-12h-9l1-8z"));

    private IconPaths() {}

    public static String path(String name) {
        String p = PATHS.get(name);
        if (p == null) throw new IllegalArgumentException("No icon named " + name);
        return p;
    }
}
