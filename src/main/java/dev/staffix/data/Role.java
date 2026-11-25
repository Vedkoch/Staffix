// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.data;

import dev.staffix.Util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A staff role made in /staff manage. Its position (slot) in that menu is its rank: slot 0 is the highest role.
 * Permissions are stored as catalog ids (see RoleCommands), not raw nodes.
 */
public final class Role {
    public final String id;
    public volatile String name;
    public volatile int slot;
    public final Set<String> commands = new LinkedHashSet<>();
    public final Set<UUID> members = new LinkedHashSet<>();

    public Role(String id, String name, int slot) {
        this.id = id;
        this.name = name;
        this.slot = slot;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("slot", slot);
        m.put("commands", new ArrayList<>(commands));
        List<String> mem = new ArrayList<>();
        for (UUID u : members) mem.add(u.toString());
        m.put("members", mem);
        return m;
    }

    public static Role fromMap(Map<?, ?> m) {
        Role r = new Role(Util.str(m, "id", "role"), Util.str(m, "name", "Role"), Util.intv(m, "slot", 0));
        if (m.get("commands") instanceof List<?> l) for (Object o : l) r.commands.add(String.valueOf(o));
        if (m.get("members") instanceof List<?> l) {
            for (Object o : l) {
                try {
                    r.members.add(UUID.fromString(String.valueOf(o)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return r;
    }
}
