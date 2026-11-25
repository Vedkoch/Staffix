// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Durations;
import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.data.Report;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** /reports - every open report plus the ones reviewed in the last hour. Not tied to any player's panel. */
public final class ReportsMenu extends Menu {
    private int page = 0;

    public ReportsMenu(Staffix plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        Map<String, String> ph = new HashMap<>();
        ph.put("open", String.valueOf(plugin.reports().openCount()));
        return plugin.menus().title("reports.title", ph);
    }

    static Map<String, String> placeholders(Staffix plugin, Report r) {
        Map<String, String> ph = new HashMap<>();
        ph.put("id", r.id);
        ph.put("player", r.targetName);
        ph.put("reporter", r.reporterName);
        ph.put("reason", r.reason);
        ph.put("date", plugin.date(r.time));
        ph.put("status", r.status.substring(0, 1) + r.status.substring(1).toLowerCase());
        ph.put("reviewer", r.reviewer);
        ph.put("reviewed", r.reviewedAt == 0 ? "-" : plugin.date(r.reviewedAt));
        ph.put("remaining", r.isOpen() ? "-" : Durations.span(Math.max(0, plugin.reports().expiresIn(r))));
        return ph;
    }

    private ItemStack render(Report r) {
        Map<String, String> ph = placeholders(plugin, r);
        var m = plugin.menus();
        if (r.isOpen()) return m.item("reports.entry-open", ph, Bukkit.getOfflinePlayer(r.target));
        return m.item(r.status.equals(Report.RESOLVED) ? "reports.entry-resolved" : "reports.entry-denied", ph);
    }

    @Override
    protected void build() {
        List<Report> all = plugin.reports().visible();
        int pages = Math.max(1, (int) Math.ceil(all.size() / 45.0));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= all.size()) break;
            Report r = all.get(idx);
            if (r.isOpen()) set(i, render(r), e -> go(new ReportReviewMenu(plugin, viewer, r)));
            else set(i, render(r));
        }
        if (all.isEmpty()) {
            set(plugin.menus().slot("reports.empty", 22), plugin.menus().item("reports.empty", null));
        }
        fillRow(5);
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
