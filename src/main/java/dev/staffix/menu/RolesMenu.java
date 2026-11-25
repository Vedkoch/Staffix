// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Role;
import dev.staffix.manager.RoleManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * /staff manage (operators only). The chest is the hierarchy: slot 0 (top-left) is the highest role, then
 * left to right, top to bottom. Click an empty slot to add a role, click a role to edit it,
 * shift-click a role and then click any slot to move it (a role already there swaps places).
 */
public final class RolesMenu extends Menu {
    private Role picked;

    public RolesMenu(Staffix plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("roles.title", null);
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
        List<String> icons = plugin.getConfig().getStringList("roles.icons");
        for (int slot = 0; slot < RoleManager.SLOTS; slot++) {
            final int s = slot;
            Role r = plugin.roles().at(slot);
            if (r == null) {
                Map<String, String> ph = new HashMap<>();
                ph.put("slot", String.valueOf(slot + 1));
                set(slot, m.item(picked == null ? "roles.empty" : "roles.empty-move", ph), e -> emptyClick(s));
                continue;
            }
            int rank = plugin.roles().rankOf(r);
            Map<String, String> ph = new HashMap<>();
            ph.put("role", r.name);
            ph.put("rank", String.valueOf(rank + 1));
            ph.put("slot", String.valueOf(r.slot + 1));
            ph.put("commands", String.valueOf(r.commands.size()));
            ph.put("members", String.valueOf(r.members.size()));
            Material icon = icons.isEmpty() ? Material.SHIELD
                    : Items.material(icons.get(Math.min(rank, icons.size() - 1)), Material.SHIELD);
            List<String> lore = new ArrayList<>(m.list("roles.entry.lore"));
            if (r == picked) lore.add(m.str("roles.picked", "<green>Selected - click a slot to place it"));
            set(slot, Items.make(icon, Text.item(m.str("roles.entry.name", "<gold><bold>{role}"), ph),
                    Text.itemList(lore, ph), r == picked), e -> roleClick(r, e));
        }
        fillRow(5);
        set(m.slot("roles.info", 47), m.item("roles.info", null));
        set(m.slot("roles.leaderboard", 51), m.item("roles.leaderboard", Map.of("time", plugin.leaderboard().timeLeft())), e -> {
            if (!denied()) go(new LeaderboardMenu(plugin, viewer, () -> new RolesMenu(plugin, viewer).open()));
        });
        closeButton();
    }

    private void emptyClick(int slot) {
        if (denied()) return;
        if (picked != null) {
            plugin.roles().moveTo(picked, slot);
            picked = null;
            refresh();
            return;
        }
        plugin.prompts().ask(viewer, "prompt-role-name", Map.of(), text -> {
            if (!viewer.isOp()) {
                plugin.send(viewer, "manage-denied");
                return;
            }
            if (!RoleManager.validName(text)) {
                plugin.send(viewer, "role-invalid-name");
            } else if (plugin.roles().byName(text.trim()) != null) {
                plugin.send(viewer, "role-exists", Map.of("role", text.trim()));
            } else if (plugin.roles().at(slot) != null) {
                plugin.send(viewer, "role-slot-taken");
            } else {
                Role r = plugin.roles().create(text, slot);
                plugin.staffLog().log(viewer, "ROLE_CREATE", null, r.name, "");
                plugin.send(viewer, "role-created", Map.of("role", r.name));
            }
            new RolesMenu(plugin, viewer).open();
        }, () -> new RolesMenu(plugin, viewer).open());
    }

    private void roleClick(Role r, InventoryClickEvent e) {
        if (denied()) return;
        if (picked != null) {
            if (picked != r) plugin.roles().moveTo(picked, r.slot);
            picked = null;
            refresh();
            return;
        }
        if (e.isShiftClick()) {
            picked = r;
            refresh();
            return;
        }
        go(new RoleMembersMenu(plugin, viewer, r));
    }
}
