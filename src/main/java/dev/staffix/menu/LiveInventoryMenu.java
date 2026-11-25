// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Snapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;

/**
 * Editable view of the target's REAL inventory. Every change is written to the player slot by slot,
 * and changes the player makes themselves are pulled into the view every few ticks.
 * Staff can take anything out, put things in, or clear the whole inventory (after a confirm + backup).
 */
public final class LiveInventoryMenu extends TargetMenu {
    private final Player tp;
    private final ItemStack[] synced = new ItemStack[41];
    private BukkitTask refresher;
    private boolean pushQueued;

    public LiveInventoryMenu(Staffix plugin, Player viewer, Player targetPlayer) {
        super(plugin, viewer, targetPlayer.getUniqueId(), targetPlayer.getName());
        this.tp = targetPlayer;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("liveinv.title", ph());
    }

    @Override
    public void open() {
        super.open();
        refresher = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (!tp.isOnline()) {
                viewer.closeInventory();
                return;
            }
            pull();
        }, 5L, 5L);
    }

    @Override
    protected void build() {
        for (int s = 41; s < 54; s++) inv.setItem(s, plugin.menus().filler());
        fillRow(5);
        for (int idx = 0; idx < 41; idx++) {
            ItemStack cur = tp.getInventory().getItem(idx);
            synced[idx] = cur == null ? null : cur.clone();
            inv.setItem(InvLayout.slotOf(idx), cur == null ? null : cur.clone());
        }
        var m = plugin.menus();
        set(m.slot("liveinv.info", 49), Items.make(
                Items.material(m.str("liveinv.info.material", "BOOK"), Material.BOOK),
                Text.item(m.str("liveinv.info.name", "<light_purple>Live inventory"), ph()),
                Text.itemList(m.list("liveinv.info.lore"), ph()), false));

        if (viewer.hasPermission(Perms.ENDERCHEST)) {
            set(m.slot("liveinv.enderchest", 47), m.item("liveinv.enderchest", ph()),
                    e -> go(new LiveEnderChestMenu(plugin, viewer, tp)));
        }
        if (viewer.hasPermission(Perms.LIVEINV_CLEAR)) {
            set(m.slot("liveinv.clear", 51), m.item("liveinv.clear", ph()), e -> askClear());
        }
        backButton(this::backToMain);
    }

    // ------------------------------------------------------------ clear

    private void askClear() {
        go(new ConfirmMenu(plugin, viewer, target, targetName, "clear", "confirm-clear.title",
                List.of("<red>Removes ALL items and armor", "<gray>from <white>{player}<gray>'s inventory.",
                        "<gray>A backup snapshot is saved first."),
                () -> {
                    doClear();
                    go(new LiveInventoryMenu(plugin, viewer, tp));
                },
                () -> go(new LiveInventoryMenu(plugin, viewer, tp))));
    }

    private void doClear() {
        if (!tp.isOnline() || !viewer.hasPermission(Perms.LIVEINV_CLEAR)) return;
        plugin.snapshots().take(tp, Snapshot.BACKUP);
        tp.getInventory().clear();
        tp.updateInventory();
        plugin.send(viewer, "inventory-cleared", Map.of("player", targetName));
        plugin.getLogger().info(viewer.getName() + " cleared the inventory of " + targetName);
    }

    // ------------------------------------------------------------ sync

    /** Player -> view. Slots the staff member has edited but not yet pushed are left alone. */
    private void pull() {
        for (int idx = 0; idx < 41; idx++) {
            int slot = InvLayout.slotOf(idx);
            ItemStack cur = tp.getInventory().getItem(idx);
            if (!Items.same(cur, synced[idx]) && Items.same(inv.getItem(slot), synced[idx])) {
                inv.setItem(slot, cur == null ? null : cur.clone());
                synced[idx] = cur == null ? null : cur.clone();
            }
        }
    }

    /** View -> player. Only slots that differ from the last synced state are written. */
    private void push() {
        pushQueued = false;
        if (!tp.isOnline()) return;
        for (int idx = 0; idx < 41; idx++) {
            ItemStack gui = inv.getItem(InvLayout.slotOf(idx));
            if (!Items.same(gui, synced[idx])) {
                tp.getInventory().setItem(idx, gui == null || gui.getType().isAir() ? null : gui.clone());
                synced[idx] = gui == null ? null : gui.clone();
            }
        }
    }

    private void queuePush() {
        if (pushQueued) return;
        pushQueued = true;
        plugin.runLater(this::push);
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        if (e.getClickedInventory() == null) return;
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
            return;
        }
        if (e.getClickedInventory() == inv) {
            if (InvLayout.idxOf(e.getSlot()) < 0) {
                super.onClick(e); // decoration / buttons: cancelled, runs button action
                return;
            }
            queuePush();
        } else if (e.isShiftClick() || e.getAction() == InventoryAction.HOTBAR_SWAP) {
            queuePush();
        }
    }

    @Override
    public void onDrag(InventoryDragEvent e) {
        for (int raw : e.getRawSlots()) {
            if (raw < 54 && InvLayout.idxOf(raw) < 0) {
                e.setCancelled(true);
                return;
            }
        }
        queuePush();
    }

    @Override
    public void onClose(InventoryCloseEvent e) {
        if (refresher != null) refresher.cancel();
        push();
    }
}
