// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.data;

import dev.staffix.Util;

import java.util.LinkedHashMap;
import java.util.Map;

/** One history entry: BAN, MUTE, UNBAN, UNMUTE, WARN or KICK. For WARN / KICK the reason is stored in offenceName. */
public final class Punishment {
    public static final String BAN = "BAN", MUTE = "MUTE", UNBAN = "UNBAN", UNMUTE = "UNMUTE", WARN = "WARN", KICK = "KICK";

    public final String id;
    public final String type;
    public final String offence;      // ladder id (alting, spamming...) or "-"
    public final String offenceName;  // display name
    public final String duration;     // duration key (3d, perm) or "-"
    public final String staff;
    public final long time;
    public final long expires;        // -1 = permanent, 0 = not applicable

    public Punishment(String id, String type, String offence, String offenceName, String duration,
                      String staff, long time, long expires) {
        this.id = id;
        this.type = type;
        this.offence = offence;
        this.offenceName = offenceName;
        this.duration = duration;
        this.staff = staff;
        this.time = time;
        this.expires = expires;
    }

    public boolean expired() {
        return expires > 0 && expires <= System.currentTimeMillis();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("type", type);
        m.put("offence", offence);
        m.put("offence-name", offenceName);
        m.put("duration", duration);
        m.put("staff", staff);
        m.put("time", time);
        m.put("expires", expires);
        return m;
    }

    public static Punishment fromMap(Map<?, ?> m) {
        return new Punishment(
                Util.str(m, "id", "?"), Util.str(m, "type", BAN), Util.str(m, "offence", "-"),
                Util.str(m, "offence-name", "-"), Util.str(m, "duration", "-"), Util.str(m, "staff", "?"),
                Util.lng(m, "time", 0), Util.lng(m, "expires", 0));
    }
}
