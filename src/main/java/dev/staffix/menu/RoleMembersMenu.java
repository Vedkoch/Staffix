// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.Role;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Players in a role. Click a head to remove them, or add somebody by typing their name. One role per player. */
public final class RoleMembersMenu extends Menu {
    private final Role role;
    private int page = 0;

    public RoleMembersMenu(Staffix plugin, Player viewer, Role role) {
        super(plugin, viewer);
        this.role = role;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("role-members.title", Map.of("role", role.name));
    }

    private boolean denied() {
        if (viewer.isOp()) return false;
        viewer.closeInventory();
        plugin.send(viewer, "manage-denied");
        return true;
    }

    @Override
    protected void build() {
        var m = plugin.menus();
        List<UUID> all = new ArrayList<>(role.members);
        int pages = Math.max(1, (int) Math.ceil(all.size() / 45.0));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= all.size()) break;
            UUID u = all.get(idx);
            Map<String, String> ph = new HashMap<>();
            ph.put("player", plugin.data().nameOf(u));
            ph.put("role", role.name);
            ph.put("online", Bukkit.getPlayer(u) != null ? "Yes" : "No");
            final String memberName = plugin.data().nameOf(u);
            set(i, m.item("role-members.member", ph, Bukkit.getOfflinePlayer(u)), e -> {
                if (denied()) return;
                go(new MemberMenu(plugin, viewer, role, u, memberName));
            });
        }
        fillRow(5);
        set(m.slot("role-members.add", 47), m.item("role-members.add", Map.of("role", role.name)), e -> {
            if (denied()) return;
            plugin.prompts().ask(viewer, "prompt-member", Map.of("role", role.name), text -> {
                if (!viewer.isOp()) {
                    plugin.send(viewer, "manage-denied");
                    return;
                }
                UUID u = plugin.data().resolve(text);
                if (u == null) {
                    plugin.send(viewer, "player-not-found", Map.of("player", text));
                } else {
                    plugin.roles().addMember(role, u);
                    plugin.staffLog().log(viewer, "ROLE_ADD", u, plugin.data().nameOf(u), "added to " + role.name);
                    plugin.send(viewer, "role-member-added", Map.of("player", plugin.data().nameOf(u), "role", role.name));
                }
                new RoleMembersMenu(plugin, viewer, role).open();
            }, () -> new RoleMembersMenu(plugin, viewer, role).open());
        });
        set(m.slot("role-members.settings", 51), m.item("role-members.settings", Map.of("role", role.name)), e -> {
            if (!denied()) go(new RoleMenu(plugin, viewer, role));
        });
        backButton(() -> go(new RolesMenu(plugin, viewer)));
        closeButton();
        if (page > 0) {
            set(m.slot("common.prev", 48), m.item("common.prev", null), e -> {
                page--;
                refresh();
            });
        }
        if (page < pages - 1) {
            set(m.slot("common.next", 50), m.item("common.next", null), e -> {
                page++;
                refresh();
            });
        }
    }
}
