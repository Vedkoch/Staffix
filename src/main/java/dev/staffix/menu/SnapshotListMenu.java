// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Snapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Snapshots of one type (newest first). Click one to open the inventory replica. */
public final class SnapshotListMenu extends PagedMenu<Snapshot> {
    private final String type;
    private final Runnable back;

    public SnapshotListMenu(Staffix plugin, Player viewer, UUID target, String targetName, String type, Runnable back) {
        super(plugin, viewer, target, targetName);
        this.type = type;
        this.back = back;
    }

    @Override
    protected List<Snapshot> entries() {
        return plugin.snapshots().list(target, type);
    }

    static Map<String, String> describe(Staffix plugin, Snapshot s) {
        Map<String, String> ph = new HashMap<>();
        ph.put("date", plugin.date(s.time));
        ph.put("world", s.world);
        ph.put("coords", String.format(Locale.ROOT, "%.1f, %.1f, %.1f", s.x, s.y, s.z));
        ph.put("health", String.format(Locale.ROOT, "%.1f", s.health));
        ph.put("level", String.valueOf(s.level));
        ph.put("reason", s.reason);
        ph.put("killer", s.killer);
        ph.put("ping", s.ping + "ms");
        ph.put("avgping", s.avgPing + "ms");
        ph.put("tps", String.format(Locale.ROOT, "%.2f", s.tpsAvg));
        ph.put("tps1", String.format(Locale.ROOT, "%.2f", s.tps1));
        ph.put("combat", s.combat ? "<red>Yes" : "<green>No");
        return ph;
    }

    /** Lore lines for a snapshot. Death snapshots include ping / TPS / coords / reason / combat. */
    static List<String> lines(Snapshot s) {
        List<String> l = new ArrayList<>();
        l.add("<gray>World: <white>{world}");
        l.add("<gray>Coords: <white>{coords}");
        l.add("<gray>Health: <white>{health}  <gray>Level: <white>{level}");
        if (s.death) {
            l.add("");
            l.add("<gray>Reason of death: <white>{reason}");
            l.add("<gray>Killer: <white>{killer}");
            l.add("<gray>In combat: {combat}");
            l.add("<gray>Player ping: <white>{ping}");
            l.add("<gray>Average server ping: <white>{avgping}");
            l.add("<gray>Average TPS: <white>{tps} <dark_gray>(1m: {tps1})");
        }
        return l;
    }

    @Override
    protected ItemStack render(Snapshot s) {
        Map<String, String> ph = describe(plugin, s);
        // {combat} carries MiniMessage colour tags, so it is substituted here instead of via Text.fill
        List<String> raw = new ArrayList<>();
        for (String l : lines(s)) raw.add(l.replace("{combat}", ph.get("combat")));
        ph.remove("combat");
        List<Component> lore = Text.itemList(raw, ph);
        lore.add(Component.empty());
        lore.add(Text.item("<yellow>Click to open inventory", null));
        Material m = Items.material(plugin.menus().str("snapshot-list.materials." + s.type, "CHEST"), Material.CHEST);
        return Items.make(m, Text.item("<gold>{date}", ph), lore, false);
    }

    @Override
    protected void clicked(Snapshot s, InventoryClickEvent e) {
        go(new SnapshotViewMenu(plugin, viewer, target, targetName, s,
                () -> go(new SnapshotListMenu(plugin, viewer, target, targetName, type, back))));
    }

    @Override
    protected Component menuTitle() {
        Map<String, String> ph = ph();
        ph.put("type", type.substring(0, 1) + type.substring(1).toLowerCase(Locale.ROOT));
        return plugin.menus().title("snapshot-list.title", ph);
    }

    @Override
    protected void back() {
        back.run();
    }
}
