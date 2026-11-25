// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.listener;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Locale;

/** Everything a staff member in staff mode is NOT allowed to do. */
public final class StaffModeListener implements Listener {
    private final Staffix plugin;

    public StaffModeListener(Staffix plugin) {
        this.plugin = plugin;
    }

    private boolean active(Entity e) {
        return e instanceof Player p && plugin.staffMode().isActive(p);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (active(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (active(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (active(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (active(e.getPlayer())) e.setCancelled(true);
    }

    /** No combat: staff deal no damage to players, mobs or anything else. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) damager = shooter;
        if (active(damager)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        if (active(e.getRemover())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player p && active(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (active(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (active(e.getEntity())) e.setCancelled(true);
    }

    /** Mobs ignore staff in staff mode. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (active(e.getTarget())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        if (!active(e.getPlayer())) return;
        e.setUseItemInHand(Event.Result.DENY); // no spawn eggs, boats, ender pearls, flint & steel ...
        if (e.getAction() == Action.PHYSICAL || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            e.setUseInteractedBlock(Event.Result.DENY); // no trampling farmland, no pressure plates, no block hits
        }
    }

    /** Only Staffix commands (and the ones listed in config staff-mode.allowed-commands) work in staff mode. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!plugin.staffMode().isActive(p) || p.hasPermission(Perms.STAFFMODE_BYPASS)) return;

        String label = e.getMessage().substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (label.isEmpty()) return;

        Command cmd = plugin.getServer().getCommandMap().getCommand(label);
        if (cmd instanceof PluginCommand pc && pc.getPlugin() == plugin) return;

        String bare = label.contains(":") ? label.substring(label.indexOf(':') + 1) : label;
        for (String allowed : plugin.getConfig().getStringList("staff-mode.allowed-commands")) {
            if (allowed.equalsIgnoreCase(bare)) return;
        }
        e.setCancelled(true);
        plugin.send(p, "staffmode-command-blocked");
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent e) {
        plugin.staffMode().leave(e.getPlayer(), true);
    }
}
