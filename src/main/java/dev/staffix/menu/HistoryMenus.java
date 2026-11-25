// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Factories for the transaction and spawner history menus (read-only paged lists). */
public final class HistoryMenus {
    private HistoryMenus() {}

    public static Menu transactions(Staffix plugin, Player viewer, UUID target, String targetName, Runnable back) {
        return new LogMenu(plugin, viewer, "logs.transactions.title", plugin.placeholders(target, targetName),
                LogLines.transactions(plugin, plugin.transactions().list(target)), back);
    }

    public static Menu spawners(Staffix plugin, Player viewer, UUID target, String targetName, Runnable back) {
        return new LogMenu(plugin, viewer, "logs.spawners.title", plugin.placeholders(target, targetName),
                LogLines.spawners(plugin, plugin.spawners().list(target)), back);
    }
}
