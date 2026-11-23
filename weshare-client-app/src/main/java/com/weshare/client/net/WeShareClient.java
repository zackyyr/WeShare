package com.weshare.client.net;

/** One-shot helper: authenticate, fetch the package listing, hang up. */
public final class WeShareClient {
    private WeShareClient() {}

    public static PackageInfo fetchPackage(ServerAddress addr, String code) throws WeShareException {
        try (PackageSession s = PackageSession.open(addr, code)) {
            return s.refresh();
        }
    }
}
