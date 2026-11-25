// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.listener;

import dev.staffix.Durations;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.PlayerData;
import dev.staffix.data.Snapshot;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Locale;
import java.util.Map;

/** Ban/mute enforcement, IP tracking, snapshots, combat tagging, combat logout and frozen logout. */
public final class PlayerListener implements Listener {
    private final Staffix plugin;

    public PlayerListener(Staffix plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ login

    @EventHandler(priority = EventPriority.HIGH)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        PlayerData d = plugin.data().get(e.getUniqueId(), e.getName());
        if (d.isBanned()) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, plugin.punishments().banScreen(d.activeBan));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.roles().apply(p); // role permissions first, so the staff flag below is right
        if (p.hasPermission(Perms.MENU)) plugin.discord().staffPresence(p, true);
        plugin.data().recordJoin(p);
        PlayerData d = plugin.data().get(p.getUniqueId());
        d.staff = p.hasPermission(Perms.MENU);
        d.exempt = p.hasPermission(Perms.EXEMPT);
        // expire finished bans / mutes
        if (d.activeBan != null && d.activeBan.expired()) d.activeBan = null;
        if (d.activeMute != null && d.activeMute.expired()) d.activeMute = null;
        plugin.data().save(d);

        plugin.snapshots().take(p, Snapshot.JOIN);
        if (d.frozen) { // still frozen from before they left - stays frozen until staff unfreezes
            plugin.freeze().showTitle(p);
            plugin.send(p, "frozen-target", Map.of("player", p.getName(), "staff", "-"));
        }
        if (plugin.getConfig().getBoolean("alt-alert", true)) {
            int alts = plugin.data().linked(p.getUniqueId()).size();
            if (alts > 0) {
                plugin.notifyStaff("alt-alert", Map.of("player", p.getName(), "count", String.valueOf(alts)));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        FileConfiguration cfg = plugin.getConfig();
        PlayerData d = plugin.data().get(p.getUniqueId());
        d.staff = p.hasPermission(Perms.MENU);
        d.exempt = p.hasPermission(Perms.EXEMPT);
        d.lastSeen = System.currentTimeMillis();

        // a real logout (not a kick / server stop). Timeouts count too unless disabled.
        PlayerQuitEvent.QuitReason reason = e.getReason();
        boolean left = !plugin.getServer().isStopping()
                && (reason == PlayerQuitEvent.QuitReason.DISCONNECTED
                || (reason == PlayerQuitEvent.QuitReason.TIMED_OUT
                && cfg.getBoolean("freeze.logout-ban.include-timeouts", true)));

        plugin.snapshots().take(p, Snapshot.QUIT);

        // ---- logged out while in combat = death
        GameMode gm = p.getGameMode();
        if (left && cfg.getBoolean("combat.logout-kills", true) && plugin.combat().inCombat(p)
                && !p.isDead() && (gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE)) {
            plugin.combat().markLogout(p.getUniqueId());
            p.setHealth(0.0);
        }

        // ---- logged out while frozen = temporary ban, still frozen when they come back
        boolean banned = false;
        if (left && d.frozen && cfg.getBoolean("freeze.logout-ban.enabled", true)) {
            String dur = cfg.getString("freeze.logout-ban.duration", "1h");
            String why = cfg.getString("freeze.logout-ban.reason", "Logged out while frozen");
            banned = plugin.punishments().autoBan(p.getUniqueId(), p.getName(), "freeze_logout", why, dur, "Staffix (auto)");
            if (banned) {
                plugin.notifyStaff("frozen-quit-ban", Map.of("player", p.getName(), "duration", Durations.label(dur)));
            }
        }
        if (d.frozen && !banned) plugin.notifyStaff("frozen-quit", Map.of("player", p.getName()));

        plugin.data().save(d);
        plugin.snapshots().unload(p.getUniqueId());
        plugin.combat().clear(p.getUniqueId());
        if (p.hasPermission(Perms.MENU)) plugin.discord().staffPresence(p, false);
        plugin.roles().remove(p);
    }

    // ------------------------------------------------------------ mute

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data().get(p.getUniqueId());
        if (!d.isMuted()) return;
        e.setCancelled(true);
        p.sendMessage(plugin.msg("muted-chat", muteInfo(d)));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data().get(p.getUniqueId());
        String label = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        if (label.contains(":")) label = label.substring(label.indexOf(':') + 1);

        if (d.isMuted() && plugin.getConfig().getStringList("mute.blocked-commands").contains(label)) {
            e.setCancelled(true);
            p.sendMessage(plugin.msg("muted-chat", muteInfo(d)));
            return;
        }
        if (d.frozen && !plugin.getConfig().getStringList("freeze.allowed-commands").contains(label)) {
            e.setCancelled(true);
            plugin.send(p, "frozen-cmd");
        }
    }

    private Map<String, String> muteInfo(PlayerData d) {
        long left = d.activeMute.expires < 0 ? -1 : d.activeMute.expires - System.currentTimeMillis();
        return Map.of("offence", d.activeMute.offenceName, "remaining", Durations.span(left));
    }

    // ------------------------------------------------------------ combat

    /**
     * Player-vs-player hits start combat for both players. A hit you cause on yourself (your own ender pearl,
     * your own wind charge, your own arrow) never does, and staff in staff mode never take part.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Entity damager = e.getDamager();
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) damager = shooter;
        if (!(damager instanceof Player attacker)) return;
        if (attacker.getUniqueId().equals(victim.getUniqueId())) return;
        if (e.getDamage() <= 0) return;
        if (plugin.staffMode().isActive(attacker) || plugin.staffMode().isActive(victim)) return;
        plugin.combat().mark(attacker);
        plugin.combat().mark(victim);
    }

    // ------------------------------------------------------------ death

    /** Custom death message for combat logouts. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeathMessage(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (!plugin.combat().logoutPending(p.getUniqueId())) return;
        String msg = plugin.getConfig().getString("combat.logout-message", "<red>{player} <gray>logged out in combat");
        e.deathMessage(Text.parse(msg, Map.of("player", p.getName())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        boolean logout = plugin.combat().consumeLogout(p.getUniqueId());
        String reason = Text.plain(e.deathMessage());
        String killer = "-";
        EntityDamageEvent last = p.getLastDamageCause();
        if (logout) {
            reason = plugin.getConfig().getString("combat.logout-reason", "Combat logout");
        } else if (reason.isBlank()) {
            reason = last == null ? "Unknown" : last.getCause().name();
        }
        if (p.getKiller() != null) {
            killer = p.getKiller().getName();
        } else if (last instanceof EntityDamageByEntityEvent byEntity) {
            Entity src = byEntity.getDamager();
            if (src instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) src = shooter;
            killer = src.getName();
        }
        boolean combat = logout || plugin.combat().inCombat(p) || !killer.equals("-");
        plugin.snapshots().takeDeath(p, reason, killer, combat);
        plugin.combat().clear(p.getUniqueId());
        // killing a player ends your own combat timer too
        Player k = p.getKiller();
        if (k != null && k != p && plugin.getConfig().getBoolean("combat.end-on-kill", true)) plugin.combat().release(k);
    }
}
