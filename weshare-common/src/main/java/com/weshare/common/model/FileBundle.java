package com.weshare.common.model;

import java.util.List;

/** A named "package" of files that can be assigned to groups. */
public record FileBundle(String id, String name, List<FileEntry> files) {
    public FileBundle {
        files = files == null ? List.of() : List.copyOf(files);
    }

    public long totalSize() {
        long t = 0;
        for (FileEntry f : files) t += f.size();
        return t;
    }

    public FileBundle withName(String newName) {
        return new FileBundle(id, newName, files);
    }

    public FileBundle withFiles(List<FileEntry> newFiles) {
        return new FileBundle(id, name, newFiles);
    }
}
