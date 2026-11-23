package com.weshare.common.util;

/** Human-readable sizes, speeds and durations. */
public final class Format {
    private Format() {}

    public static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double v = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int i = -1;
        do {
            v /= 1024.0;
            i++;
        } while (v >= 1024.0 && i < units.length - 1);
        if (v >= 100) return String.format(java.util.Locale.ROOT, "%.0f %s", v, units[i]);
        if (v >= 10) return String.format(java.util.Locale.ROOT, "%.1f %s", v, units[i]);
        return String.format(java.util.Locale.ROOT, "%.2f %s", v, units[i]);
    }

    public static String speed(double bytesPerSec) {
        if (bytesPerSec < 1) return "0 B/s";
        return size((long) bytesPerSec) + "/s";
    }

    public static String percent(long done, long total) {
        if (total <= 0) return "100%";
        return (int) Math.min(100, (done * 100.0) / total) + "%";
    }

    /** e.g. "1m 05s", "12s", "—" when unknown. */
    public static String duration(long seconds) {
        if (seconds < 0) return "—";
        if (seconds < 60) return seconds + "s";
        long m = seconds / 60, s = seconds % 60;
        if (m < 60) return String.format(java.util.Locale.ROOT, "%dm %02ds", m, s);
        long h = m / 60;
        m = m % 60;
        return String.format(java.util.Locale.ROOT, "%dh %02dm", h, m);
    }
}
