package pl.code321.playercheatsstats.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class Format {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private Format() {
    }

    public static String date(long millis) {
        return DATE.format(Instant.ofEpochMilli(millis));
    }

    public static String duration(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        return minutes / 60 + "h " + minutes % 60 + "m";
    }

    public static int percent(double fraction) {
        return (int) Math.round(fraction * 100);
    }

    /** Suspicion palette requested for the unified player score. */
    public static String suspicionColor(int value) {
        int score = Math.max(0, Math.min(100, value));
        if (score >= 75) return "&c";
        if (score >= 60) return "&6";
        return "&a";
    }

    /** Twenty segments, rounded to the nearest one. A negative value means no data. */
    public static String bar(int value, String color) {
        if (value < 0) return "&8[░░░░░░░░░░░░░░░░░░░░] -";
        int clamped = Math.min(100, value);
        int filled = (int) Math.round(clamped / 5.0);
        return "&8[" + color + "█".repeat(filled) + "&8" + "░".repeat(20 - filled) + "] " + color + clamped + "%";
    }
}