// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.listener;

import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.manager.PlayerHistory;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.Locale;

/**
 * Records economy commands (/shop, /ah, /cf, /order ... - the list is in config.yml) and spawners that players
 * break or place. Only actions the server really accepted are recorded (cancelled ones are skipped).
 */
public final class HistoryListener implements Listener {
    private final Staffix plugin;

    public HistoryListener(Staffix plugin) {
        this.plugin = plugin;
    }

    private static String clip(String s, int max) {
        String t = s.replaceAll("\\p{Cntrl}", " ").trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String pretty(String raw) {
        StringBuilder sb = new StringBuilder();
        for (String part : raw.toLowerCase(Locale.ROOT).split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    private PlayerHistory.Entry entry(Player p, String kind, String label, String detail) {
        Location l = p.getLocation();
        return new PlayerHistory.Entry(System.currentTimeMillis(), kind, label, detail,
                l.getWorld() == null ? "?" : l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    // ------------------------------------------------------------ transactions

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!plugin.getConfig().getBoolean("transactions.enabled", true)) return;
        String msg = e.getMessage();
        if (msg.length() < 2) return;
        String[] parts = msg.substring(1).trim().split("\\s+", 2);
        String label = parts[0].toLowerCase(Locale.ROOT);
        if (label.contains(":")) label = label.substring(label.indexOf(':') + 1);
        if (label.isEmpty() || label.contains(".")) return;

        ConfigurationSection cmds = plugin.getConfig().getConfigurationSection("transactions.commands");
        if (cmds == null) return;
        String category = cmds.getString(label);
        if (category == null || category.isBlank()) return;

        Player p = e.getPlayer();
        plugin.transactions().add(p.getUniqueId(), entry(p, category, clip(msg, 120), ""));
    }

    // ------------------------------------------------------------ spawners

    private String spawnerType(Block b) {
        if (b.getState() instanceof CreatureSpawner cs) {
            EntityType t = cs.getSpawnedType();
            if (t != null) return pretty(t.name()) + " spawner";
        }
        return "Spawner";
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (e.getBlock().getType() != Material.SPAWNER) return;
        if (!plugin.getConfig().getBoolean("spawners.enabled", true)) return;
        Player p = e.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        String used = Items.isAir(tool) ? "Hand" : pretty(tool.getType().name())
                + (tool.containsEnchantment(Enchantment.SILK_TOUCH) ? " (Silk Touch)" : "");
        Block b = e.getBlock();
        plugin.spawners().add(p.getUniqueId(), new PlayerHistory.Entry(System.currentTimeMillis(), "BREAK",
                spawnerType(b), used, b.getWorld().getName(), b.getX(), b.getY(), b.getZ()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (e.getBlockPlaced().getType() != Material.SPAWNER) return;
        if (!plugin.getConfig().getBoolean("spawners.enabled", true)) return;
        Block b = e.getBlockPlaced();
        String type = null;
        ItemStack inHand = e.getItemInHand();
        if (inHand != null && inHand.getItemMeta() instanceof BlockStateMeta bsm
                && bsm.getBlockState() instanceof CreatureSpawner cs && cs.getSpawnedType() != null) {
            type = pretty(cs.getSpawnedType().name()) + " spawner";
        }
        if (type == null) type = spawnerType(b);
        plugin.spawners().add(e.getPlayer().getUniqueId(), new PlayerHistory.Entry(System.currentTimeMillis(), "PLACE",
                type, "", b.getWorld().getName(), b.getX(), b.getY(), b.getZ()));
    }
}
