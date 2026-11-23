package com.weshare.common.util;

/** Filename sanitising shared by the server (storage) and client (downloads). */
public final class FileNames {
    private FileNames() {}

    /** Strips path components and illegal characters; never returns empty, "." or "..". */
    public static String sanitize(String name) {
        if (name == null) name = "";
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.replaceAll("[\\p{Cntrl}<>:\"|?*]", "_").trim();
        while (name.startsWith(".")) name = name.substring(1);
        if (name.isEmpty()) name = "file";
        return name;
    }
}
