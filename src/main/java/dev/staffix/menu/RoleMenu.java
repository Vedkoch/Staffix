// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.Role;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

/** One role: add commands, manage members, rename or remove it. */
public final class RoleMenu extends Menu {
    private final Role role;
    private boolean confirmRemove;

    public RoleMenu(Staffix plugin, Player viewer, Role role) {
        super(plugin, viewer);
        this.role = role;
    }

    @Override
    protected int size() {
        return 36;
    }

    private Map<String, String> ph() {
        Map<String, String> ph = new HashMap<>();
        ph.put("role", role.name);
        ph.put("rank", String.valueOf(plugin.roles().rankOf(role) + 1));
        ph.put("slot", String.valueOf(role.slot + 1));
        ph.put("commands", String.valueOf(role.commands.size()));
        ph.put("members", String.valueOf(role.members.size()));
        return ph;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("role.title", ph());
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
        set(m.slot("role.info", 4), m.item("role.info", ph));
        set(m.slot("role.commands", 11), m.item("role.commands", ph), e -> {
            if (!denied()) go(new RoleCommandsMenu(plugin, viewer, role));
        });
        set(m.slot("role.members", 13), m.item("role.members", ph), e -> {
            if (!denied()) go(new RoleMembersMenu(plugin, viewer, role));
        });
        set(m.slot("role.rename", 15), m.item("role.rename", ph), e -> {
            if (denied()) return;
            plugin.prompts().ask(viewer, "prompt-role-rename", ph, text -> {
                if (!viewer.isOp()) {
                    plugin.send(viewer, "manage-denied");
                    return;
                }
                if (!dev.staffix.manager.RoleManager.validName(text)) {
                    plugin.send(viewer, "role-invalid-name");
                } else if (plugin.roles().byName(text.trim()) != null && plugin.roles().byName(text.trim()) != role) {
                    plugin.send(viewer, "role-exists", Map.of("role", text.trim()));
                } else {
                    plugin.roles().rename(role, text);
                    plugin.send(viewer, "role-renamed", Map.of("role", role.name));
                }
                new RoleMenu(plugin, viewer, role).open();
            }, () -> new RoleMenu(plugin, viewer, role).open());
        });

        String key = confirmRemove ? "role.remove-confirm" : "role.remove";
        set(m.slot("role.remove", 22), m.item(key, ph), e -> {
            if (denied()) return;
            if (!confirmRemove) {
                confirmRemove = true;
                refresh();
                return;
            }
            plugin.staffLog().log(viewer, "ROLE_DELETE", null, role.name, "");
            plugin.roles().delete(role);
            plugin.send(viewer, "role-removed", Map.of("role", role.name));
            go(new RolesMenu(plugin, viewer));
        });
        backButton(() -> go(new RolesMenu(plugin, viewer)));
        closeButton();
    }
}
