// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/** A read-only, paged list (chat history, command history, staff log). Back goes wherever the opener says. */
public final class LogMenu extends Menu {
    public record Line(Material icon, String name, Map<String, String> ph, List<Component> lore) {}

    private final String titleKey;
    private final Map<String, String> titlePh;
    private final List<Line> lines;
    private final Runnable back;
    private int page = 0;

    public LogMenu(Staffix plugin, Player viewer, String titleKey, Map<String, String> titlePh, List<Line> lines, Runnable back) {
        super(plugin, viewer);
        this.titleKey = titleKey;
        this.titlePh = titlePh;
        this.lines = lines;
        this.back = back;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title(titleKey, titlePh);
    }

    @Override
    protected void build() {
        var m = plugin.menus();
        int pages = Math.max(1, (int) Math.ceil(lines.size() / 45.0));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= lines.size()) break;
            Line l = lines.get(idx);
            set(i, Items.make(l.icon(), Text.item(l.name(), l.ph()), l.lore(), false));
        }
        if (lines.isEmpty()) set(m.slot("logs.empty", 22), m.item("logs.empty", null));
        fillRow(5);
        backButton(back);
        closeButton();
        if (page > 0) {
            set(m.slot("common.prev", 48), m.item("common.prev", null), e -> {
                page--;
                refresh();
            });
        }
        if (page < pages - 1) {
            set(m.slot("common.next", 50), m.item("common.next", null), e -> {
                page++;
                refresh();
            });
        }
    }
}
