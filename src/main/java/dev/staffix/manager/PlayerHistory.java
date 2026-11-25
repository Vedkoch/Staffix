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
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A capped, per-player event history kept in data/&lt;folder&gt;/&lt;uuid&gt;.yml. Used for the transaction history
 * (shop / auction house / coinflip ... commands) and for the spawner history (broken / placed spawners).
 * Written from the main thread only; files are saved on the shared IO thread.
 */
public final class PlayerHistory {
    /** @param kind  category (transactions) or BREAK / PLACE (spawners)
     *  @param label what happened: the command typed, or the spawner type
     *  @param detail extra info (the tool used to break a spawner) */
    public record Entry(long time, String kind, String label, String detail, String world, int x, int y, int z) {}

    private static final class Log {
        final ArrayDeque<Entry> q = new ArrayDeque<>();
        boolean dirty;
    }

    private final Staffix plugin;
    private final File dir;
    private final String capPath;
    private final Map<UUID, Log> cache = new ConcurrentHashMap<>();
    private final AtomicInteger pending = new AtomicInteger();

    /** @param folder  sub folder of data/   @param capPath config path of the max-entries setting */
    public PlayerHistory(Staffix plugin, String folder, String capPath) {
        this.plugin = plugin;
        this.dir = new File(new File(plugin.getDataFolder(), "data"), folder);
        this.capPath = capPath;
    }

    private int cap() {
        return Math.max(10, Math.min(2000, plugin.getConfig().getInt(capPath, 200)));
    }

    private Log log(UUID u) {
        return cache.computeIfAbsent(u, this::load);
    }

    private Log load(UUID u) {
        Log l = new Log();
        File f = new File(dir, u + ".yml");
        if (f.exists()) {
            YamlConfiguration c = YamlConfiguration.loadConfiguration(f);
            for (Map<?, ?> m : c.getMapList("entries")) {
                l.q.addLast(new Entry(Util.lng(m, "t", 0), Util.str(m, "k", "?"), Util.str(m, "l", ""),
                        Util.str(m, "d", ""), Util.str(m, "w", "?"), Util.intv(m, "x", 0), Util.intv(m, "y", 0),
                        Util.intv(m, "z", 0)));
            }
        }
        return l;
    }

    public void add(UUID u, Entry e) {
        Log l = log(u);
        synchronized (l) {
            l.q.addLast(e);
            int max = cap();
            while (l.q.size() > max) l.q.removeFirst();
            l.dirty = true;
        }
    }

    /** Newest first. */
    public List<Entry> list(UUID u) {
        Log l = log(u);
        synchronized (l) {
            List<Entry> out = new ArrayList<>(l.q.size());
            for (Iterator<Entry> it = l.q.descendingIterator(); it.hasNext(); ) out.add(it.next());
            return out;
        }
    }

    private static String yaml(Log l) {
        YamlConfiguration c = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Entry e : l.q) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("t", e.time());
            m.put("k", e.kind());
            m.put("l", e.label());
            m.put("d", e.detail());
            m.put("w", e.world());
            m.put("x", e.x());
            m.put("y", e.y());
            m.put("z", e.z());
            list.add(m);
        }
        c.set("entries", list);
        return c.saveToString();
    }

    /** Main thread, once a minute: save changed logs on the IO thread and forget logs of offline players. */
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
                pending.incrementAndGet();
                plugin.data().async(() -> {
                    try {
                        plugin.data().write(f, content);
                    } finally {
                        pending.decrementAndGet();
                    }
                });
            }
        }
        // only forget a log once nothing is waiting to be written (a reload could otherwise read an old file)
        if (pending.get() == 0) {
            cache.entrySet().removeIf(en -> {
                synchronized (en.getValue()) {
                    return Bukkit.getPlayer(en.getKey()) == null && !en.getValue().dirty;
                }
            });
        }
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
