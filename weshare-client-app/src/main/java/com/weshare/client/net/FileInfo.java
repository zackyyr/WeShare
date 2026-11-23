package com.weshare.client.net;

/** A file as announced by FILE_LIST. */
public record FileInfo(String fileId, String name, long size, String checksum) {}
