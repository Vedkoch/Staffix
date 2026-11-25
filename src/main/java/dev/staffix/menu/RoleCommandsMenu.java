// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.RoleCommands;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Role;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Toggle which commands / panel buttons this role has. Green + glowing = the role has it. */
public final class RoleCommandsMenu extends Menu {
    private final Role role;

    public RoleCommandsMenu(Staffix plugin, Player viewer, Role role) {
        super(plugin, viewer);
        this.role = role;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("role-commands.title", Map.of("role", role.name));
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
        int slot = 0;
        for (RoleCommands.Entry x : RoleCommands.ALL) {
            boolean on = role.commands.contains(x.id());
            Map<String, String> ph = new HashMap<>();
            ph.put("label", x.label());
            ph.put("command", x.command());
            ph.put("desc", x.desc());
            List<String> lore = new ArrayList<>();
            lore.add("<gray>" + "{desc}");
            lore.add("<gray>Gives: <white>{command}");
            lore.add("");
            lore.add(on ? m.str("role-commands.on", "<green>Enabled <gray>- click to remove")
                    : m.str("role-commands.off", "<red>Disabled <gray>- click to add"));
            set(slot++, Items.make(x.icon(),
                    Text.item((on ? "<green><bold>" : "<red><bold>") + "{label}", ph),
                    Text.itemList(lore, ph), on), e -> {
                if (denied()) return;
                plugin.roles().toggle(role, x.id());
                refresh();
            });
        }
        fillRow(5);
        Map<String, String> ph = Map.of("role", role.name);
        set(m.slot("role-commands.enable-all", 47), m.item("role-commands.enable-all", ph), e -> {
            if (denied()) return;
            plugin.roles().setAll(role, true);
            refresh();
        });
        set(m.slot("role-commands.disable-all", 51), m.item("role-commands.disable-all", ph), e -> {
            if (denied()) return;
            plugin.roles().setAll(role, false);
            refresh();
        });
        backButton(() -> go(new RoleMenu(plugin, viewer, role)));
        closeButton();
    }
}
