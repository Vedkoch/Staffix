// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Staffix;
import dev.staffix.Util;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What staff did: bans, mutes, warns, kicks, freezes, report reviews and role changes. Newest entries are kept
 * (last 3000 overall) in data/staff-log.yml and shown per staff member in /staff manage. Main thread only.
 */
public final class StaffLog {
    public record Entry(long time, UUID staff, String staffName, String action, UUID target, String targetName, String detail) {}

    private static final int CAP = 3000;
    private static final UUID CONSOLE = new UUID(0L, 0L);
    /** Role changes are also shown to the person they happened to. */
    private static final Set<String> ROLE_ACTIONS = Set.of("ROLE_ADD", "PROMOTE", "DEMOTE", "ROLE_REMOVE");

    private final Staffix plugin;
    private final File file;
    private final List<Entry> entries = new ArrayList<>();
    private boolean dirty;

    public StaffLog(Staffix plugin) {
        this.plugin = plugin;
        this.file = new File(new File(plugin.getDataFolder(), "data"), "staff-log.yml");
        if (!file.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> m : c.getMapList("entries")) {
            entries.add(new Entry(Util.lng(m, "t", 0), uuid(Util.str(m, "staff", "")), Util.str(m, "staff-name", "?"),
                    Util.str(m, "action", "?"), uuid(Util.str(m, "target", "")), Util.str(m, "target-name", "-"),
                    Util.str(m, "detail", "")));
        }
    }

    private static UUID uuid(String s) {
        try {
            return s == null || s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** @param target may be null (e.g. creating a role); targetName is then shown instead */
    public synchronized void log(CommandSender staff, String action, UUID target, String targetName, String detail) {
        UUID id = staff instanceof Player p ? p.getUniqueId() : CONSOLE;
        add(new Entry(System.currentTimeMillis(), id, staff.getName(), action, target,
                targetName == null ? "-" : targetName, detail == null ? "" : detail));
    }

    /** An action done by the plugin itself (e.g. the automatic ban for logging out frozen). No points. */
    public synchronized void logSystem(String who, String action, UUID target, String targetName, String detail) {
        add(new Entry(System.currentTimeMillis(), CONSOLE, who, action, target,
                targetName == null ? "-" : targetName, detail == null ? "" : detail));
    }

    private void add(Entry e) {
        entries.add(e);
        while (entries.size() > CAP) entries.remove(0);
        dirty = true;
        int points = plugin.leaderboard().record(e);   // 3 points per punishment, weekly leaderboard
        plugin.discord().activity(e, points);           // embed in the staff-log channel
    }

    /** Newest first, everybody. */
    public synchronized List<Entry> recentAll(int max) {
        List<Entry> out = new ArrayList<>();
        for (int i = entries.size() - 1; i >= 0 && out.size() < max; i--) out.add(entries.get(i));
        return out;
    }

    /** Newest first. */
    public synchronized List<Entry> recent(UUID member, int max) {
        List<Entry> out = new ArrayList<>();
        for (int i = entries.size() - 1; i >= 0 && out.size() < max; i--) {
            Entry e = entries.get(i);
            boolean mine = member.equals(e.staff());
            boolean aboutMe = member.equals(e.target()) && ROLE_ACTIONS.contains(e.action());
            if (mine || aboutMe) out.add(e);
        }
        return out;
    }

    private synchronized String yaml() {
        YamlConfiguration c = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Entry e : entries) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("t", e.time());
            m.put("staff", e.staff() == null ? "" : e.staff().toString());
            m.put("staff-name", e.staffName());
            m.put("action", e.action());
            if (e.target() != null) m.put("target", e.target().toString());
            m.put("target-name", e.targetName());
            m.put("detail", e.detail());
            list.add(m);
        }
        c.set("entries", list);
        return c.saveToString();
    }

    /** Save on the IO thread if anything changed. */
    public synchronized void flush() {
        if (!dirty) return;
        dirty = false;
        final String y = yaml();
        plugin.data().async(() -> plugin.data().write(file, y));
    }

    /** Save right now (server shutdown). */
    public synchronized void flushNow() {
        if (!dirty) return;
        dirty = false;
        plugin.data().write(file, yaml());
    }
}
