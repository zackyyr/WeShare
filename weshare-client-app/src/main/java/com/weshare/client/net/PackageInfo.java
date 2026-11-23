package com.weshare.client.net;

import java.util.List;

public record PackageInfo(String groupName, String packageName, boolean hasPackage, List<FileInfo> files) {}
