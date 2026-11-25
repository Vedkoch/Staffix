// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Punishment;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Step 1 of ban / mute: choose the offence (Alting, Hacking, Spamming ...). */
public final class OffenceMenu extends TargetMenu {
    private final String kind; // "ban" or "mute"

    public OffenceMenu(Staffix plugin, Player viewer, UUID target, String targetName, String kind) {
        super(plugin, viewer, target, targetName);
        this.kind = kind;
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("offence-select." + kind + "-title", ph());
    }

    @Override
    protected void build() {
        fillFrame();
        List<String> ids = new ArrayList<>(plugin.offenceIds(kind));
        int n = ids.size();
        int start = 9 + Math.max(0, (9 - n) / 2);
        String type = kind.equals("ban") ? Punishment.BAN : Punishment.MUTE;
        String color = kind.equals("ban") ? "<red>" : "<gold>";

        for (int i = 0; i < n && i < 7; i++) {
            String id = ids.get(i);
            ConfigurationSection sec = plugin.getConfig().getConfigurationSection(Perms.section(kind) + "." + id);
            if (sec == null) continue;
            String display = sec.getString("display", id);
            Map<String, String> ph = new HashMap<>();
            ph.put("player", targetName);
            ph.put("type", kind);
            ph.put("count", String.valueOf(data().count(type, id)));
            Material icon = Items.material(sec.getString("icon"), Material.PAPER);

            if (!Perms.hasAnyTier(viewer, plugin.getConfig(), kind, id)) {
                set(start + i, Items.make(Material.BARRIER, Text.item("<red>" + display + " <dark_gray>(locked)", null),
                        Text.itemList(plugin.menus().list("common.locked.lore"), ph), false));
                continue;
            }
            List<Component> lore = Text.itemList(plugin.menus().list("offence-select.lore"), ph);
            set(start + i, Items.make(icon, Text.item(color + "<bold>" + display, null), lore, false),
                    e -> go(new DurationMenu(plugin, viewer, target, targetName, kind, id)));
        }
        backButton(this::backToMain);
        closeButton();
    }
}
