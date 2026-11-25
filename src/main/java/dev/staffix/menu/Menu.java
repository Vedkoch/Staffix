// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Base class: a chest GUI where every slot is a button and all item movement is blocked. */
public abstract class Menu implements InventoryHolder {
    protected final Staffix plugin;
    protected final Player viewer;
    protected Inventory inv;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

    protected Menu(Staffix plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    protected abstract int size();

    protected abstract Component title();

    protected abstract void build();

    public void open() {
        inv = Bukkit.createInventory(this, size(), title());
        build();
        viewer.openInventory(inv);
    }

    public void refresh() {
        inv.clear();
        actions.clear();
        build();
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    // ------------------------------------------------------------ helpers

    protected void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        if (slot < 0 || slot >= inv.getSize()) return;
        inv.setItem(slot, item);
        if (action != null) actions.put(slot, action);
    }

    protected void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    protected void fillRow(int row) {
        for (int c = 0; c < 9; c++) inv.setItem(row * 9 + c, plugin.menus().filler());
    }

    /** Grey glass around the outer edge (the "outer layer"). */
    protected void fillFrame() {
        int rows = inv.getSize() / 9;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < 9; c++) {
                if (r == 0 || r == rows - 1 || c == 0 || c == 8) inv.setItem(r * 9 + c, plugin.menus().filler());
            }
        }
    }

    /** Open another menu on the next tick (safe to call from inside a click handler). */
    protected void go(Menu next) {
        plugin.runLater(next::open);
    }

    protected void closeButton() {
        int slot = inv.getSize() == 54 ? plugin.menus().slot("common.close", 49) : inv.getSize() - 5;
        set(slot, plugin.menus().item("common.close", null), e -> viewer.closeInventory());
    }

    protected void backButton(Runnable back) {
        int slot = inv.getSize() == 54 ? plugin.menus().slot("common.back", 45) : inv.getSize() - 9;
        set(slot, plugin.menus().item("common.back", null), e -> back.run());
    }

    // ------------------------------------------------------------ events

    public void onClick(InventoryClickEvent e) {
        e.setCancelled(true);
        if (e.getClickedInventory() != inv) return;
        Consumer<InventoryClickEvent> a = actions.get(e.getSlot());
        if (a != null) {
            viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1f);
            a.accept(e);
        }
    }

    public void onDrag(InventoryDragEvent e) {
        e.setCancelled(true);
    }

    public void onClose(InventoryCloseEvent e) {
    }
}
