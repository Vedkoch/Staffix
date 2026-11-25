// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.PlayerData;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

/** A menu about one specific player (online or offline). */
public abstract class TargetMenu extends Menu {
    protected final UUID target;
    protected final String targetName;

    protected TargetMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer);
        this.target = target;
        this.targetName = targetName;
    }

    protected PlayerData data() {
        return plugin.data().get(target, targetName);
    }

    protected Map<String, String> ph() {
        return plugin.placeholders(target, targetName);
    }

    protected void backToMain() {
        plugin.runLater(() -> new MainMenu(plugin, viewer, target, targetName).open());
    }
}
