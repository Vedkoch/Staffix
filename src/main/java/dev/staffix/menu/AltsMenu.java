// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.PlayerData;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Accounts that share an IP with the target. */
public final class AltsMenu extends PagedMenu<UUID> {
    private Map<UUID, Set<String>> links = new LinkedHashMap<>();

    public AltsMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer, target, targetName);
    }

    @Override
    protected List<UUID> entries() {
        links = plugin.data().linked(target);
        return new ArrayList<>(links.keySet());
    }

    @Override
    protected ItemStack render(UUID alt) {
        PlayerData d = plugin.data().get(alt);
        String name = plugin.data().nameOf(alt);
        boolean showIps = viewer.hasPermission(Perms.ALTS_IP);
        Map<String, String> ph = new HashMap<>();
        ph.put("alt", name);
        ph.put("status", Bukkit.getPlayer(alt) != null ? "Online" : "Offline");
        ph.put("ban", d.isBanned() ? "Yes - " + plugin.describe(d.activeBan) : "No");
        ph.put("ips", showIps ? String.join(", ", links.getOrDefault(alt, Set.of())) : "Hidden");
        return plugin.menus().item("alts.entry", ph, Bukkit.getOfflinePlayer(alt));
    }

    @Override
    protected void clicked(UUID alt, InventoryClickEvent e) {
        go(new MainMenu(plugin, viewer, alt, plugin.data().nameOf(alt)));
    }

    @Override
    protected Component menuTitle() {
        return plugin.menus().title("alts.title", ph());
    }

    @Override
    protected void back() {
        backToMain();
    }

    @Override
    protected void build() {
        super.build();
        // Info tag listing every IP of the target (only for staff with staffix.alts.ip)
        List<Component> lore = new ArrayList<>();
        if (viewer.hasPermission(Perms.ALTS_IP)) {
            for (String ip : data().ips) lore.add(Text.item("<gray>- <white>{ip}", Map.of("ip", ip)));
            if (lore.isEmpty()) lore.add(Text.item("<gray>No IP recorded yet.", null));
        } else {
            lore.add(Text.item("<red>You may not view IP addresses.", null));
        }
        lore.add(Text.item("<gray>Linked accounts: <white>{n}", Map.of("n", String.valueOf(links.size()))));
        set(plugin.menus().slot("alts.info", 49), Items.make(Material.NAME_TAG,
                Text.item(plugin.menus().str("alts.info.name", "<gold>Known IPs"), ph()), lore, false));
    }
}
