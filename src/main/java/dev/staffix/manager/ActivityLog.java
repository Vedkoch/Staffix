// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Staffix;
import dev.staffix.Util;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The last 50 chat / private messages and the last 50 commands of every player, kept in data/activity/&lt;uuid&gt;.yml.
 * Written from chat (async) and command (main) events, so every access to a log is synchronized.
 */
public final class ActivityLog {
    public record Line(long time, String text) {}

    public static final int MAX = 50;

    private static final class Log {
        final ArrayDeque<Line> chat = new ArrayDeque<>();
        final ArrayDeque<Line> commands = new ArrayDeque<>();
        boolean dirty;
    }

    private final Staffix plugin;
    private final File dir;
    private final Map<UUID, Log> cache = new ConcurrentHashMap<>();

    public ActivityLog(Staffix plugin) {
        this.plugin = plugin;
        this.dir = new File(new File(plugin.getDataFolder(), "data"), "activity");
    }

    private Log log(UUID u) {
        return cache.computeIfAbsent(u, this::load);
    }

    private Log load(UUID u) {
        Log l = new Log();
        File f = new File(dir, u + ".yml");
        if (f.exists()) {
            YamlConfiguration c = YamlConfiguration.loadConfiguration(f);
            read(c, "chat", l.chat);
            read(c, "commands", l.commands);
        }
        return l;
    }

    private static void read(YamlConfiguration c, String key, ArrayDeque<Line> into) {
        for (Map<?, ?> m : c.getMapList(key)) into.addLast(new Line(Util.lng(m, "t", 0), Util.str(m, "x", "")));
        while (into.size() > MAX) into.removeFirst();
    }

    private static String clip(String s) {
        String t = s.replaceAll("\\p{Cntrl}", " ").trim();
        return t.length() > 256 ? t.substring(0, 256) : t;
    }

    public void addChat(UUID u, String text) {
        add(u, text, true);
    }

    public void addCommand(UUID u, String text) {
        add(u, text, false);
    }

    private void add(UUID u, String text, boolean chat) {
        if (text == null || text.isBlank()) return;
        Log l = log(u);
        synchronized (l) {
            ArrayDeque<Line> q = chat ? l.chat : l.commands;
            q.addLast(new Line(System.currentTimeMillis(), clip(text)));
            while (q.size() > MAX) q.removeFirst();
            l.dirty = true;
        }
    }

    /** Newest first. */
    public List<Line> chat(UUID u) {
        Log l = log(u);
        synchronized (l) {
            return reversed(l.chat);
        }
    }

    /** Newest first. */
    public List<Line> commands(UUID u) {
        Log l = log(u);
        synchronized (l) {
            return reversed(l.commands);
        }
    }

    private static List<Line> reversed(ArrayDeque<Line> q) {
        List<Line> out = new ArrayList<>(q.size());
        for (Iterator<Line> it = q.descendingIterator(); it.hasNext(); ) out.add(it.next());
        return out;
    }

    private static String yaml(Log l) {
        YamlConfiguration c = new YamlConfiguration();
        c.set("chat", maps(l.chat));
        c.set("commands", maps(l.commands));
        return c.saveToString();
    }

    private static List<Map<String, Object>> maps(ArrayDeque<Line> q) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Line x : q) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("t", x.time());
            m.put("x", x.text());
            out.add(m);
        }
        return out;
    }

    /** Main thread. Saves changed logs on the IO thread and forgets logs of offline players. */
    public void flush() {
        for (Map.Entry<UUID, Log> en : cache.entrySet()) {
            Log l = en.getValue();
            String y = null;
            synchronized (l) {
                if (l.dirty) {
                    l.dirty = false;
                    y = yaml(l);
                }
            }
            if (y != null) {
                final String content = y;
                final File f = new File(dir, en.getKey() + ".yml");
                plugin.data().async(() -> plugin.data().write(f, content));
            }
        }
        cache.entrySet().removeIf(en -> Bukkit.getPlayer(en.getKey()) == null && !en.getValue().dirty);
    }

    /** Shutdown: write everything now. */
    public void flushNow() {
        for (Map.Entry<UUID, Log> en : cache.entrySet()) {
            Log l = en.getValue();
            synchronized (l) {
                if (!l.dirty) continue;
                l.dirty = false;
                plugin.data().write(new File(dir, en.getKey() + ".yml"), yaml(l));
            }
        }
    }
}
