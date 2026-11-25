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
import java.util.UUID;

/** "Are you sure?" step used for permanent punishments, clearing inventories and restoring snapshots. */
public final class ConfirmMenu extends TargetMenu {
    private final String kind;
    private final String titleKey;
    private final List<String> lines;
    private final Runnable yes;
    private final Runnable no;

    public ConfirmMenu(Staffix plugin, Player viewer, UUID target, String targetName, String kind,
                       List<String> lines, Runnable yes, Runnable no) {
        this(plugin, viewer, target, targetName, kind, "confirm.title", lines, yes, no);
    }

    public ConfirmMenu(Staffix plugin, Player viewer, UUID target, String targetName, String kind, String titleKey,
                       List<String> lines, Runnable yes, Runnable no) {
        super(plugin, viewer, target, targetName);
        this.kind = kind;
        this.titleKey = titleKey;
        this.lines = lines;
        this.yes = yes;
        this.no = no;
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        Map<String, String> ph = ph();
        ph.put("type", kind);
        return plugin.menus().title(titleKey, ph);
    }

    @Override
    protected void build() {
        fillFrame();
        var m = plugin.menus();
        Map<String, String> ph = ph();
        set(m.slot("confirm.yes", 11), m.item("confirm.yes", ph), e -> yes.run());
        set(m.slot("confirm.no", 15), m.item("confirm.no", ph), e -> no.run());
        set(m.slot("confirm.info", 13), Items.make(Items.material(m.str("confirm.info.material", "PAPER"), Material.PAPER),
                Text.item(m.str("confirm.info.name", "{player}"), ph), Text.itemList(lines, ph), false));
    }
}
