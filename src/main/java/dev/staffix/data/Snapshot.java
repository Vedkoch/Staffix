// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.data;

import dev.staffix.Util;

import java.util.LinkedHashMap;
import java.util.Map;

/** A point-in-time copy of a player's inventory plus context. Death snapshots also carry server/player stats. */
public final class Snapshot {
    public static final String JOIN = "JOIN", QUIT = "QUIT", PERIODIC = "PERIODIC", DEATH = "DEATH",
            BACKUP = "BACKUP";

    public String type;
    public long time;
    public String world = "?";
    public double x, y, z;
    public int level;
    public double health;
    public String inventory = "";   // base64 of 41 serialized item stacks

    // death only
    public boolean death;
    public int avgPing = -1, ping = -1;
    public double tps1 = 20, tpsAvg = 20;
    public String reason = "-", killer = "-";
    public boolean combat;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("time", time);
        m.put("world", world);
        m.put("x", x);
        m.put("y", y);
        m.put("z", z);
        m.put("level", level);
        m.put("health", health);
        m.put("inventory", inventory);
        if (death) {
            m.put("death", true);
            m.put("avg-ping", avgPing);
            m.put("ping", ping);
            m.put("tps-1m", tps1);
            m.put("tps-avg", tpsAvg);
            m.put("reason", reason);
            m.put("killer", killer);
            m.put("combat", combat);
        }
        return m;
    }

    public static Snapshot fromMap(Map<?, ?> m) {
        Snapshot s = new Snapshot();
        s.type = Util.str(m, "type", PERIODIC);
        s.time = Util.lng(m, "time", 0);
        s.world = Util.str(m, "world", "?");
        s.x = Util.dbl(m, "x", 0);
        s.y = Util.dbl(m, "y", 0);
        s.z = Util.dbl(m, "z", 0);
        s.level = Util.intv(m, "level", 0);
        s.health = Util.dbl(m, "health", 0);
        s.inventory = Util.str(m, "inventory", "");
        s.death = Util.bool(m, "death", false);
        s.avgPing = Util.intv(m, "avg-ping", -1);
        s.ping = Util.intv(m, "ping", -1);
        s.tps1 = Util.dbl(m, "tps-1m", 20);
        s.tpsAvg = Util.dbl(m, "tps-avg", 20);
        s.reason = Util.str(m, "reason", "-");
        s.killer = Util.str(m, "killer", "-");
        s.combat = Util.bool(m, "combat", false);
        return s;
    }
}
