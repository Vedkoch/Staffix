// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.RoleCommands;
import dev.staffix.Staffix;
import dev.staffix.data.Role;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Staff roles made in /staff manage (stored in data/roles.yml). A role's slot is its rank (slot 0 = highest).
 * A player has at most one role; their permissions come from that role through a permission attachment, so
 * no permission plugin is needed. Main thread only.
 */
public final class RoleManager {
    public static final int SLOTS = 45;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9 _-]{2,24}");

    private final Staffix plugin;
    private final File file;
    private final List<Role> roles = new ArrayList<>();
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    public RoleManager(Staffix plugin) {
        this.plugin = plugin;
        this.file = new File(new File(plugin.getDataFolder(), "data"), "roles.yml");
        if (file.exists()) {
            YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
            for (Map<?, ?> m : c.getMapList("roles")) roles.add(Role.fromMap(m));
        }
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Role r : roles) list.add(r.toMap());
        c.set("roles", list);
        final String yaml = c.saveToString();
        plugin.data().async(() -> plugin.data().write(file, yaml));
    }

    // ------------------------------------------------------------ lookup

    /** Highest rank first. */
    public List<Role> sorted() {
        List<Role> out = new ArrayList<>(roles);
        out.sort(Comparator.comparingInt(r -> r.slot));
        return out;
    }

    public Role at(int slot) {
        for (Role r : roles) if (r.slot == slot) return r;
        return null;
    }

    public Role byName(String name) {
        for (Role r : roles) if (r.name.equalsIgnoreCase(name)) return r;
        return null;
    }

    /** 0 = highest rank. */
    public int rankOf(Role role) {
        return sorted().indexOf(role);
    }

    public Role roleOf(UUID u) {
        for (Role r : roles) if (r.members.contains(u)) return r;
        return null;
    }

    /** @return true if the staff member's role is strictly higher than the target's role (both must have one). */
    public boolean outranks(UUID staff, UUID target) {
        Role a = roleOf(staff), b = roleOf(target);
        return a != null && b != null && a != b && a.slot < b.slot;
    }

    public static boolean validName(String s) {
        return s != null && NAME.matcher(s.trim()).matches();
    }

    // ------------------------------------------------------------ editing

    public Role create(String name, int slot) {
        String base = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        String id = base;
        int n = 2;
        while (byId(id) != null) id = base + "-" + n++;
        Role r = new Role(id, name.trim(), slot);
        roles.add(r);
        save();
        return r;
    }

    private Role byId(String id) {
        for (Role r : roles) if (r.id.equals(id)) return r;
        return null;
    }

    public void rename(Role r, String name) {
        r.name = name.trim();
        save();
    }

    /** Move a role to a slot; if another role is there the two swap places. */
    public void moveTo(Role r, int slot) {
        if (slot < 0 || slot >= SLOTS || r.slot == slot) return;
        Role other = at(slot);
        if (other != null) other.slot = r.slot;
        r.slot = slot;
        save();
    }

    public void delete(Role r) {
        List<UUID> members = new ArrayList<>(r.members);
        roles.remove(r);
        save();
        for (UUID u : members) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) apply(p);
        }
    }

    public boolean toggle(Role r, String commandId) {
        boolean on = !r.commands.remove(commandId);
        if (on) r.commands.add(commandId);
        save();
        reapply(r);
        return on;
    }

    public void setAll(Role r, boolean on) {
        r.commands.clear();
        if (on) r.commands.addAll(RoleCommands.allIds());
        save();
        reapply(r);
    }

    /** Puts a player in a role (and takes them out of any other one). */
    public void addMember(Role r, UUID u) {
        for (Role other : roles) other.members.remove(u);
        r.members.add(u);
        save();
        Player p = Bukkit.getPlayer(u);
        if (p != null) apply(p);
    }

    public void removeMember(Role r, UUID u) {
        r.members.remove(u);
        save();
        Player p = Bukkit.getPlayer(u);
        if (p != null) apply(p);
    }

    private void reapply(Role r) {
        for (UUID u : r.members) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) apply(p);
        }
    }

    // ------------------------------------------------------------ permissions

    /** (Re)build the permissions of one online player from their role. */
    public void apply(Player p) {
        boolean had = detach(p);
        Role r = roleOf(p.getUniqueId());
        if (r != null) {
            PermissionAttachment a = p.addAttachment(plugin);
            for (String node : RoleCommands.nodes(r.commands)) a.setPermission(node, true);
            attachments.put(p.getUniqueId(), a);
        }
        if (had || r != null) p.updateCommands();
    }

    public void remove(Player p) {
        detach(p);
    }

    public void removeAll() {
        for (Player p : Bukkit.getOnlinePlayers()) detach(p);
        attachments.clear();
    }

    private boolean detach(Player p) {
        PermissionAttachment a = attachments.remove(p.getUniqueId());
        if (a == null) return false;
        try {
            p.removeAttachment(a);
        } catch (IllegalArgumentException ignored) {
        }
        return true;
    }
}
