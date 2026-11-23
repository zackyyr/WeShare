package com.weshare.common.model;

/** One file inside a {@link FileBundle}. {@code storedPath} is relative to {@code data/storage/}. */
public record FileEntry(String id, String name, long size, String checksum, String storedPath) {}
