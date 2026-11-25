// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Durations;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.manager.ActivityLog;
import dev.staffix.manager.PlayerHistory;
import dev.staffix.manager.StaffLog;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Turns log entries into menu items. Texts are put in through placeholders, so players cannot inject formatting. */
final class LogLines {
    private LogLines() {}

    static List<String> wrap(String s, int width) {
        List<String> out = new ArrayList<>();
        String rest = s == null ? "" : s;
        while (rest.length() > width) {
            int cut = rest.lastIndexOf(' ', width);
            if (cut < width / 2) cut = width;
            out.add(rest.substring(0, cut).trim());
            rest = rest.substring(cut).trim();
        }
        if (!rest.isEmpty() || out.isEmpty()) out.add(rest);
        return out;
    }

    private static void text(List<Component> lore, String color, String s) {
        for (String chunk : wrap(s, 38)) lore.add(Text.item(color + "{x}", Map.of("x", chunk)));
    }

    /** Chat or command history of one player. */
    static List<LogMenu.Line> activity(Staffix plugin, List<ActivityLog.Line> src, boolean commands) {
        long now = System.currentTimeMillis();
        List<LogMenu.Line> out = new ArrayList<>();
        for (ActivityLog.Line l : src) {
            Map<String, String> ph = new HashMap<>();
            ph.put("time", plugin.date(l.time()));
            ph.put("ago", Durations.span(Math.max(0, now - l.time())));
            Material icon = commands ? Material.COMMAND_BLOCK : l.text().startsWith("[PM") ? Material.NAME_TAG : Material.PAPER;
            List<Component> lore = new ArrayList<>();
            text(lore, "<white>", l.text());
            out.add(new LogMenu.Line(icon, "<gray>{time} <dark_gray>\u2022</dark_gray> <yellow>{ago} ago", ph, lore));
        }
        return out;
    }

    private static Material icon(String action) {
        return switch (action) {
            case "BAN" -> Material.NETHERITE_SWORD;
            case "MUTE" -> Material.NETHERITE_AXE;
            case "UNBAN", "UNMUTE" -> Material.TOTEM_OF_UNDYING;
            case "WARN" -> Material.DIAMOND_PICKAXE;
            case "KICK" -> Material.DIAMOND_HOE;
            case "FREEZE", "UNFREEZE" -> Material.SOUL_TORCH;
            case "STAFFMODE_ON", "STAFFMODE_OFF" -> Material.ENDER_PEARL;
            case "SPECTATE_ON", "SPECTATE_OFF" -> Material.ENDER_EYE;
            case "AUTO_BAN" -> Material.BARRIER;
            case "REPORT_RESOLVED" -> Material.LIME_DYE;
            case "REPORT_DENIED" -> Material.RED_DYE;
            default -> Material.NAME_TAG;
        };
    }

    private static String label(String action) {
        String s = action.toLowerCase(Locale.ROOT).replace('_', ' ');
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** What a staff member did (and role changes that happened to them). */
    static List<LogMenu.Line> staff(Staffix plugin, List<StaffLog.Entry> src) {
        long now = System.currentTimeMillis();
        List<LogMenu.Line> out = new ArrayList<>();
        for (StaffLog.Entry e : src) {
            Map<String, String> ph = new HashMap<>();
            ph.put("action", label(e.action()));
            ph.put("target", e.targetName());
            List<Component> lore = new ArrayList<>();
            lore.add(Text.item("<gray>{t} <dark_gray>(</dark_gray>{a} ago<dark_gray>)",
                    Map.of("t", plugin.date(e.time()), "a", Durations.span(Math.max(0, now - e.time())))));
            if (!e.detail().isEmpty()) text(lore, "<white>", e.detail());
            lore.add(Text.item("<gray>By: <white>{s}", Map.of("s", e.staffName())));
            out.add(new LogMenu.Line(icon(e.action()), "<yellow><bold>{action} <dark_gray>\u2022</dark_gray> <white>{target}", ph, lore));
        }
        return out;
    }

    private static String where(PlayerHistory.Entry e) {
        return e.world() + ": " + e.x() + ", " + e.y() + ", " + e.z();
    }

    /** Economy commands of one player (/shop, /ah, /cf, /order ...). */
    static List<LogMenu.Line> transactions(Staffix plugin, List<PlayerHistory.Entry> src) {
        long now = System.currentTimeMillis();
        List<LogMenu.Line> out = new ArrayList<>();
        for (PlayerHistory.Entry e : src) {
            Map<String, String> ph = new HashMap<>();
            ph.put("cat", e.kind());
            ph.put("ago", Durations.span(Math.max(0, now - e.time())));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.item("<gray>{t}", Map.of("t", plugin.date(e.time()))));
            text(lore, "<white>", e.label());
            lore.add(Text.item("<gray>At: <white>{w}", Map.of("w", where(e))));
            out.add(new LogMenu.Line(Material.EMERALD,
                    "<green><bold>{cat} <dark_gray>\u2022</dark_gray> <yellow>{ago} ago", ph, lore));
        }
        return out;
    }

    /** Spawners one player broke or placed, with coordinates and time. */
    static List<LogMenu.Line> spawners(Staffix plugin, List<PlayerHistory.Entry> src) {
        long now = System.currentTimeMillis();
        List<LogMenu.Line> out = new ArrayList<>();
        for (PlayerHistory.Entry e : src) {
            boolean broke = e.kind().equals("BREAK");
            Map<String, String> ph = new HashMap<>();
            ph.put("type", e.label());
            ph.put("ago", Durations.span(Math.max(0, now - e.time())));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.item("<gray>{t}", Map.of("t", plugin.date(e.time()))));
            lore.add(Text.item((broke ? "<gray>Broken at: " : "<gray>Placed at: ") + "<white>{w}", Map.of("w", where(e))));
            if (!e.detail().isEmpty()) lore.add(Text.item("<gray>Tool: <white>{d}", Map.of("d", e.detail())));
            out.add(new LogMenu.Line(broke ? Material.IRON_PICKAXE : Material.SPAWNER,
                    (broke ? "<red><bold>Broke" : "<green><bold>Placed")
                            + " <dark_gray>\u2022</dark_gray> <white>{type} <dark_gray>\u2022</dark_gray> <yellow>{ago} ago", ph, lore));
        }
        return out;
    }
}
