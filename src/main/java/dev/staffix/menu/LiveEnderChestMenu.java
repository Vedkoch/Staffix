// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Items;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;

/** Editable view of the target's REAL ender chest. Take, add or clear anything, any time. */
public final class LiveEnderChestMenu extends TargetMenu {
    private static final int N = 27;
    private final Player tp;
    private final ItemStack[] synced = new ItemStack[N];
    private BukkitTask refresher;
    private boolean pushQueued;

    public LiveEnderChestMenu(Staffix plugin, Player viewer, Player targetPlayer) {
        super(plugin, viewer, targetPlayer.getUniqueId(), targetPlayer.getName());
        this.tp = targetPlayer;
    }

    @Override
    protected int size() {
        return 36;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("enderchest.title", ph());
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
        fillRow(3);
        for (int i = 0; i < N; i++) {
            ItemStack cur = tp.getEnderChest().getItem(i);
            synced[i] = cur == null ? null : cur.clone();
            inv.setItem(i, cur == null ? null : cur.clone());
        }
        var m = plugin.menus();
        set(m.slot("enderchest.info", 31), m.item("enderchest.info", ph()));
        if (viewer.hasPermission(Perms.LIVEINV_CLEAR)) {
            set(m.slot("enderchest.clear", 33), m.item("enderchest.clear", ph()), e -> askClear());
        }
        backButton(this::backToMain);
    }

    private void askClear() {
        go(new ConfirmMenu(plugin, viewer, target, targetName, "clear", "confirm-clear.title",
                List.of("<red>Removes ALL items", "<gray>from <white>{player}<gray>'s ender chest."),
                () -> {
                    if (tp.isOnline() && viewer.hasPermission(Perms.LIVEINV_CLEAR)) {
                        tp.getEnderChest().clear();
                        plugin.send(viewer, "enderchest-cleared", Map.of("player", targetName));
                        plugin.getLogger().info(viewer.getName() + " cleared the ender chest of " + targetName);
                    }
                    go(new LiveEnderChestMenu(plugin, viewer, tp));
                },
                () -> go(new LiveEnderChestMenu(plugin, viewer, tp))));
    }

    private void pull() {
        for (int i = 0; i < N; i++) {
            ItemStack cur = tp.getEnderChest().getItem(i);
            if (!Items.same(cur, synced[i]) && Items.same(inv.getItem(i), synced[i])) {
                inv.setItem(i, cur == null ? null : cur.clone());
                synced[i] = cur == null ? null : cur.clone();
            }
        }
    }

    private void push() {
        pushQueued = false;
        if (!tp.isOnline()) return;
        for (int i = 0; i < N; i++) {
            ItemStack gui = inv.getItem(i);
            if (!Items.same(gui, synced[i])) {
                tp.getEnderChest().setItem(i, gui == null || gui.getType().isAir() ? null : gui.clone());
                synced[i] = gui == null ? null : gui.clone();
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
            if (e.getSlot() >= N) {
                super.onClick(e);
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
            if (raw >= N && raw < 36) {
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
