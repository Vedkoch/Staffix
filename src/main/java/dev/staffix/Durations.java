// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix;

/** Duration keys: "10m", "1h", "3d" or "perm". */
public final class Durations {
    private Durations() {}

    public static boolean isPerm(String key) {
        return "perm".equalsIgnoreCase(key);
    }

    /** @return milliseconds, -1 for permanent, 0 if invalid */
    public static long millis(String key) {
        if (key == null || key.isEmpty()) return 0;
        if (isPerm(key)) return -1;
        try {
            long n = Long.parseLong(key.substring(0, key.length() - 1));
            return switch (Character.toLowerCase(key.charAt(key.length() - 1))) {
                case 'm' -> n * 60_000L;
                case 'h' -> n * 3_600_000L;
                case 'd' -> n * 86_400_000L;
                default -> 0;
            };
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    public static String label(String key) {
        if (isPerm(key)) return "Permanent";
        try {
            long n = Long.parseLong(key.substring(0, key.length() - 1));
            char u = Character.toLowerCase(key.charAt(key.length() - 1));
            if (u == 'd' && n >= 60 && n % 30 == 0) {
                long months = n / 30;
                return months + " Month" + (months > 1 ? "s" : "");
            }
            String unit = switch (u) {
                case 'm' -> "Minute";
                case 'h' -> "Hour";
                default -> "Day";
            };
            return n + " " + unit + (n > 1 ? "s" : "");
        } catch (NumberFormatException ex) {
            return key;
        }
    }

    /** Human readable span such as "2d 3h 10m". */
    public static String span(long ms) {
        if (ms < 0) return "Permanent";
        long s = ms / 1000;
        long d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append(d).append("d ");
        if (h > 0) sb.append(h).append("h ");
        if (m > 0 || sb.isEmpty()) sb.append(Math.max(m, s < 60 ? 0 : m)).append("m");
        if (sb.toString().equals("0m")) return "<1m";
        return sb.toString().trim();
    }
}
