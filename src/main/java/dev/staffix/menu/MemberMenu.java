// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.Role;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One staff member of a role: promote, demote, remove from staff, staff logs and their last 50 commands. */
public final class MemberMenu extends Menu {
    private final Role role;
    private final UUID member;
    private final String name;

    public MemberMenu(Staffix plugin, Player viewer, Role role, UUID member, String name) {
        super(plugin, viewer);
        this.role = role;
        this.member = member;
        this.name = name;
    }

    @Override
    protected int size() {
        return 36;
    }

    private Map<String, String> ph() {
        Map<String, String> ph = new HashMap<>();
        ph.put("player", name);
        ph.put("role", role.name);
        ph.put("rank", String.valueOf(plugin.roles().rankOf(role) + 1));
        ph.put("online", Bukkit.getPlayer(member) != null ? "Yes" : "No");
        var stat = plugin.leaderboard().statOf(member);
        ph.put("points", String.valueOf(stat == null ? 0 : stat.points));
        ph.put("week-punishments", String.valueOf(stat == null ? 0 : stat.punishments()));
        ph.put("alltime", String.valueOf(plugin.leaderboard().allTimePunishments(member)));
        return ph;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("member.title", ph());
    }

    private boolean denied() {
        if (viewer.isOp()) return false;
        viewer.closeInventory();
        plugin.send(viewer, "manage-denied");
        return true;
    }

    @Override
    protected void build() {
        fillFrame();
        var m = plugin.menus();
        Map<String, String> ph = ph();
        set(m.slot("member.info", 4), m.item("member.info", ph, Bukkit.getOfflinePlayer(member)));
        set(m.slot("member.promote", 11), m.item("member.promote", ph), e -> move(-1));
        set(m.slot("member.demote", 13), m.item("member.demote", ph), e -> move(1));
        set(m.slot("member.remove", 15), m.item("member.remove", ph), e -> {
            if (denied()) return;
            plugin.roles().removeMember(role, member);
            plugin.staffLog().log(viewer, "ROLE_REMOVE", member, name, "removed from " + role.name);
            plugin.send(viewer, "role-member-removed", ph);
            go(new RoleMembersMenu(plugin, viewer, role));
        });
        set(m.slot("member.staff-log", 20), m.item("member.staff-log", ph), e -> {
            if (denied()) return;
            go(new LogMenu(plugin, viewer, "logs.staff.title", ph,
                    LogLines.staff(plugin, plugin.staffLog().recent(member, 50)),
                    () -> new MemberMenu(plugin, viewer, role, member, name).open()));
        });
        set(m.slot("member.commands", 24), m.item("member.commands", ph), e -> {
            if (denied()) return;
            go(new LogMenu(plugin, viewer, "logs.commands.title", ph,
                    LogLines.activity(plugin, plugin.activity().commands(member), true),
                    () -> new MemberMenu(plugin, viewer, role, member, name).open()));
        });
        backButton(() -> go(new RoleMembersMenu(plugin, viewer, role)));
        closeButton();
    }

    /** -1 = promote (one rank up), +1 = demote (one rank down). */
    private void move(int step) {
        if (denied()) return;
        List<Role> sorted = plugin.roles().sorted();
        int idx = sorted.indexOf(role) + step;
        if (idx < 0 || idx >= sorted.size()) {
            plugin.send(viewer, step < 0 ? "member-top" : "member-bottom", ph());
            return;
        }
        Role to = sorted.get(idx);
        plugin.roles().addMember(to, member);
        plugin.staffLog().log(viewer, step < 0 ? "PROMOTE" : "DEMOTE", member, name, role.name + " \u2192 " + to.name);
        Map<String, String> ph = ph();
        ph.put("role", to.name);
        plugin.send(viewer, step < 0 ? "member-promoted" : "member-demoted", ph);
        go(new RoleMembersMenu(plugin, viewer, to));
    }
}
