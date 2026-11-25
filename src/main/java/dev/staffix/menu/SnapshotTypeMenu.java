// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.data.Snapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

/** Chest menu: pick Join / Quit / Playing / Death snapshots. */
public final class SnapshotTypeMenu extends TargetMenu {

    public SnapshotTypeMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer, target, targetName);
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("snapshot-types.title", ph());
    }

    @Override
    protected void build() {
        fillFrame();
        for (String type : new String[]{Snapshot.JOIN, Snapshot.QUIT, Snapshot.PERIODIC, Snapshot.DEATH, Snapshot.BACKUP}) {
            Map<String, String> ph = ph();
            ph.put("count", String.valueOf(plugin.snapshots().count(target, type)));
            String path = "snapshot-types." + type;
            int slot = plugin.menus().slot(path, 10);
            boolean allowed = viewer.hasPermission(type.equals(Snapshot.DEATH) ? Perms.DEATHS : Perms.SNAPSHOTS);
            if (!allowed) {
                set(slot, plugin.menus().locked(path, ph));
                continue;
            }
            set(slot, plugin.menus().item(path, ph), e -> go(new SnapshotListMenu(plugin, viewer, target, targetName,
                    type, () -> go(new SnapshotTypeMenu(plugin, viewer, target, targetName)))));
        }
        backButton(this::backToMain);
        closeButton();
    }
}
