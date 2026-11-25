// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.Report;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Every report ever made on one player (open, resolved and denied), newest first. Opened from their panel. */
public final class PlayerReportsMenu extends PagedMenu<Report> {

    public PlayerReportsMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer, target, targetName);
    }

    @Override
    protected List<Report> entries() {
        return plugin.reports().history(target);
    }

    @Override
    protected ItemStack render(Report r) {
        String path = switch (r.status) {
            case Report.RESOLVED -> "report-history.entry-resolved";
            case Report.DENIED -> "report-history.entry-denied";
            default -> "report-history.entry-open";
        };
        return plugin.menus().item(path, ReportsMenu.placeholders(plugin, r));
    }

    @Override
    protected void clicked(Report entry, InventoryClickEvent e) {
    }

    @Override
    protected Component menuTitle() {
        return plugin.menus().title("report-history.title", ph());
    }

    @Override
    protected void back() {
        backToMain();
    }

    @Override
    protected void build() {
        super.build();
        if (entries().isEmpty()) {
            set(plugin.menus().slot("report-history.empty", 22), plugin.menus().item("report-history.empty", ph()));
        }
    }
}
