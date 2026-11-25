// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Snapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Replica of an inventory snapshot. Items cannot be taken, but staff can restore it to the player. */
public final class SnapshotViewMenu extends TargetMenu {
    private final Snapshot snap;
    private final Runnable back;

    public SnapshotViewMenu(Staffix plugin, Player viewer, UUID target, String targetName, Snapshot snap, Runnable back) {
        super(plugin, viewer, target, targetName);
        this.snap = snap;
        this.back = back;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        Map<String, String> ph = ph();
        ph.put("type", snap.type.substring(0, 1) + snap.type.substring(1).toLowerCase(Locale.ROOT));
        ph.put("date", plugin.date(snap.time));
        return plugin.menus().title("snapshot-view.title", ph);
    }

    @Override
    protected void build() {
        for (int s = 36; s < 54; s++) inv.setItem(s, plugin.menus().filler());
        ItemStack[] items = plugin.snapshots().decode(snap);
        for (int idx = 0; idx < 41; idx++) {
            int slot = InvLayout.slotOf(idx);
            if (slot >= 0 && !Items.isAir(items[idx])) inv.setItem(slot, items[idx]);
        }

        Map<String, String> ph = SnapshotListMenu.describe(plugin, snap);
        List<String> raw = new ArrayList<>();
        for (String l : SnapshotListMenu.lines(snap)) raw.add(l.replace("{combat}", ph.get("combat")));
        ph.remove("combat");
        set(plugin.menus().slot("snapshot-view.info", 49), Items.make(
                Items.material(plugin.menus().str("snapshot-view.info.material", "BOOK"), Material.BOOK),
                Text.item(plugin.menus().str("snapshot-view.info.name", "<gold>Details"), ph),
                Text.itemList(raw, ph), false));

        if (viewer.hasPermission(Perms.SNAPSHOT_RESTORE)) {
            Map<String, String> rp = ph();
            rp.put("date", plugin.date(snap.time));
            set(plugin.menus().slot("snapshot-view.restore", 51), plugin.menus().item("snapshot-view.restore", rp),
                    e -> askRestore());
        }
        backButton(back);
    }

    private void askRestore() {
        if (Bukkit.getPlayer(target) == null) {
            plugin.send(viewer, "target-offline", Map.of("player", targetName));
            return;
        }
        go(new ConfirmMenu(plugin, viewer, target, targetName, "restore", "confirm-restore.title",
                List.of("<gray>Snapshot: <white>" + plugin.date(snap.time),
                        "<red>Replaces their whole inventory!",
                        "<gray>A backup of the current one is saved first."),
                () -> {
                    doRestore();
                    go(this);
                },
                () -> go(this)));
    }

    private void doRestore() {
        Player online = Bukkit.getPlayer(target);
        if (online == null) {
            plugin.send(viewer, "target-offline", Map.of("player", targetName));
            return;
        }
        if (!viewer.hasPermission(Perms.SNAPSHOT_RESTORE)) return;
        plugin.snapshots().take(online, Snapshot.BACKUP);
        plugin.snapshots().restore(online, snap);
        Map<String, String> ph = Map.of("player", targetName, "date", plugin.date(snap.time), "staff", viewer.getName());
        plugin.send(viewer, "inventory-restored", ph);
        plugin.send(online, "inventory-restored-target", ph);
        plugin.getLogger().info(viewer.getName() + " restored the inventory of " + targetName + " from " + plugin.date(snap.time));
    }
}
