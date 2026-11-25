// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.discord;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** A Discord embed, built by hand and turned into JSON (no JSON library needed). */
public final class Embed {
    private String title = "";
    private String description = "";
    private String footer = "";
    private String timestamp = "";
    private int color = 0x5865F2;
    private final List<String[]> fields = new ArrayList<>();

    public Embed title(String s) {
        title = clip(s, 256);
        return this;
    }

    public Embed description(String s) {
        description = clip(s, 4000);
        return this;
    }

    public Embed footer(String s) {
        footer = clip(s, 2000);
        return this;
    }

    public Embed color(int rgb) {
        color = rgb;
        return this;
    }

    public Embed timestamp(long millis) {
        timestamp = Instant.ofEpochMilli(millis).toString();
        return this;
    }

    public Embed field(String name, String value, boolean inline) {
        if (fields.size() < 25) fields.add(new String[]{clip(name, 256), clip(value, 1000), inline ? "1" : "0"});
        return this;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder("{");
        if (!title.isEmpty()) sb.append("\"title\":").append(q(title)).append(',');
        if (!description.isEmpty()) sb.append("\"description\":").append(q(description)).append(',');
        sb.append("\"color\":").append(color).append(',');
        if (!timestamp.isEmpty()) sb.append("\"timestamp\":").append(q(timestamp)).append(',');
        if (!footer.isEmpty()) sb.append("\"footer\":{\"text\":").append(q(footer)).append("},");
        if (!fields.isEmpty()) {
            sb.append("\"fields\":[");
            for (int i = 0; i < fields.size(); i++) {
                String[] f = fields.get(i);
                if (i > 0) sb.append(',');
                sb.append("{\"name\":").append(q(f[0].isBlank() ? "\u200b" : f[0]))
                        .append(",\"value\":").append(q(f[1].isBlank() ? "\u200b" : f[1]))
                        .append(",\"inline\":").append(f[2].equals("1")).append('}');
            }
            sb.append("],");
        }
        sb.setLength(sb.length() - 1); // trailing comma (color is always written, so there is one)
        return sb.append('}').toString();
    }

    // ------------------------------------------------------------ helpers

    /** A JSON string literal. */
    public static String q(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    public static String clip(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
    }

    /** Stops player-written text from becoming Discord formatting. */
    public static String md(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if ("\\*_~`|>:@#".indexOf(c) >= 0) sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }
}
