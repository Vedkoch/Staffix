// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.data;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Everything stored about one player (except snapshots, which live in their own file). */
public final class PlayerData {
    public final UUID uuid;
    public volatile String name;
    public final List<String> ips = new ArrayList<>();
    public volatile Punishment activeBan;
    public volatile Punishment activeMute;
    public final List<Punishment> history = new ArrayList<>();
    public volatile boolean frozen;
    /** Permission flags captured at last join/quit so offline targets can still be protected. */
    public volatile boolean staff;
    public volatile boolean exempt;
    public long firstJoin;
    public long lastSeen;

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public boolean isBanned() {
        Punishment b = activeBan;
        return b != null && !b.expired();
    }

    public boolean isMuted() {
        Punishment m = activeMute;
        return m != null && !m.expired();
    }

    public int count(String type) {
        int n = 0;
        for (Punishment p : history) if (p.type.equals(type)) n++;
        return n;
    }

    public int count(String type, String offence) {
        int n = 0;
        for (Punishment p : history) if (p.type.equals(type) && p.offence.equals(offence)) n++;
        return n;
    }

    public void load(YamlConfiguration c) {
        name = c.getString("name", name);
        firstJoin = c.getLong("first-join", 0);
        lastSeen = c.getLong("last-seen", 0);
        frozen = c.getBoolean("frozen", false);
        staff = c.getBoolean("staff", false);
        exempt = c.getBoolean("exempt", false);
        ips.clear();
        ips.addAll(c.getStringList("ips"));
        history.clear();
        for (Map<?, ?> m : c.getMapList("history")) history.add(Punishment.fromMap(m));
        Map<?, ?> b = c.getConfigurationSection("active-ban") == null ? null
                : c.getConfigurationSection("active-ban").getValues(false);
        activeBan = b == null ? null : Punishment.fromMap(b);
        Map<?, ?> mu = c.getConfigurationSection("active-mute") == null ? null
                : c.getConfigurationSection("active-mute").getValues(false);
        activeMute = mu == null ? null : Punishment.fromMap(mu);
    }

    public String toYaml() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("name", name);
        c.set("first-join", firstJoin);
        c.set("last-seen", lastSeen);
        c.set("frozen", frozen);
        c.set("staff", staff);
        c.set("exempt", exempt);
        c.set("ips", new ArrayList<>(ips));
        List<Map<String, Object>> h = new ArrayList<>();
        for (Punishment p : history) h.add(p.toMap());
        c.set("history", h);
        Punishment b = activeBan, m = activeMute;
        if (b != null) c.createSection("active-ban", b.toMap());
        if (m != null) c.createSection("active-mute", m.toMap());
        return c.saveToString();
    }
}
