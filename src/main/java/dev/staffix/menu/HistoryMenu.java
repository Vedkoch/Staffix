// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.Punishment;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

/** Book menu: Ban / Mute / Unban / Unmute / Warn / Kick history categories. */
public final class HistoryMenu extends TargetMenu {

    public HistoryMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer, target, targetName);
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("history.title", ph());
    }

    @Override
    protected void build() {
        fillFrame();
        for (String type : new String[]{Punishment.BAN, Punishment.MUTE, Punishment.UNBAN, Punishment.UNMUTE,
                Punishment.WARN, Punishment.KICK}) {
            Map<String, String> ph = ph();
            ph.put("count", String.valueOf(data().count(type)));
            String path = "history." + type;
            set(plugin.menus().slot(path, 10), plugin.menus().item(path, ph),
                    e -> go(new HistoryListMenu(plugin, viewer, target, targetName, type)));
        }
        backButton(this::backToMain);
        closeButton();
    }
}
