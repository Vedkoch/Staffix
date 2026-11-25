// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Durations;
import dev.staffix.Staffix;
import dev.staffix.data.Punishment;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One category of the punishment history, newest first. */
public final class HistoryListMenu extends PagedMenu<Punishment> {
    private final String type;

    public HistoryListMenu(Staffix plugin, Player viewer, UUID target, String targetName, String type) {
        super(plugin, viewer, target, targetName);
        this.type = type;
    }

    @Override
    protected List<Punishment> entries() {
        List<Punishment> out = new ArrayList<>();
        for (Punishment p : data().history) if (p.type.equals(type)) out.add(p);
        Collections.reverse(out);
        return out;
    }

    @Override
    protected ItemStack render(Punishment p) {
        Map<String, String> ph = new HashMap<>();
        ph.put("id", p.id);
        ph.put("date", plugin.date(p.time));
        ph.put("staff", p.staff);
        ph.put("offence", p.offenceName);
        ph.put("duration", p.duration.equals("-") ? "-" : Durations.label(p.duration));
        ph.put("expires", p.expires == 0 ? "-" : p.expires < 0 ? "Never" : plugin.date(p.expires));
        return plugin.menus().item("history-list.entry", ph);
    }

    @Override
    protected void clicked(Punishment entry, InventoryClickEvent e) {
    }

    @Override
    protected Component menuTitle() {
        Map<String, String> ph = ph();
        ph.put("type", type);
        return plugin.menus().title("history-list.title", ph);
    }

    @Override
    protected void back() {
        go(new HistoryMenu(plugin, viewer, target, targetName));
    }
}
