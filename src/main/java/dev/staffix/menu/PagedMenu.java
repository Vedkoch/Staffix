// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/** 6-row list menu: 45 entries per page, filler bottom row with back / prev / close / next. */
public abstract class PagedMenu<T> extends TargetMenu {
    protected int page = 0;

    protected PagedMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer, target, targetName);
    }

    protected abstract List<T> entries();

    protected abstract ItemStack render(T entry);

    protected abstract void clicked(T entry, InventoryClickEvent e);

    protected abstract Component menuTitle();

    /** Where the Back button goes. */
    protected abstract void back();

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return menuTitle();
    }

    @Override
    protected void build() {
        List<T> all = entries();
        int pages = Math.max(1, (int) Math.ceil(all.size() / 45.0));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= all.size()) break;
            T t = all.get(idx);
            set(i, render(t), e -> clicked(t, e));
        }
        fillRow(5);
        backButton(this::back);
        closeButton();
        if (page > 0) {
            set(plugin.menus().slot("common.prev", 48), plugin.menus().item("common.prev", null), e -> {
                page--;
                refresh();
            });
        }
        if (page < pages - 1) {
            set(plugin.menus().slot("common.next", 50), plugin.menus().item("common.next", null), e -> {
                page++;
                refresh();
            });
        }
    }
}
