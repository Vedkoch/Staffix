// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Durations;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.PlayerData;
import dev.staffix.data.Punishment;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

/** All ban / mute / unban / unmute logic. Every check lives here so menus and commands behave identically. */
public final class PunishmentService {
    private final Staffix plugin;

    public PunishmentService(Staffix plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ protection

    /** @return true (and tells the sender why) if this target must not be punished by this sender. */
    public boolean blocked(CommandSender staff, UUID target, String targetName) {
        if (!(staff instanceof Player p)) return false; // console can do anything
        Map<String, String> ph = Map.of("player", targetName);
        if (p.getUniqueId().equals(target)) {
            plugin.send(staff, "cannot-self", ph);
            return true;
        }
        PlayerData d = plugin.data().get(target, targetName);
        Player online = Bukkit.getPlayer(target);
        boolean exempt = online != null ? online.hasPermission(Perms.EXEMPT) : d.exempt;
        for (String s : plugin.getConfig().getStringList("exempt-players")) {
            if (s.equalsIgnoreCase(targetName) || s.equalsIgnoreCase(target.toString())) exempt = true;
        }
        if (exempt) {
            plugin.send(staff, "cannot-exempt", ph);
            return true;
        }
        boolean isStaff = online != null ? online.hasPermission(Perms.MENU) : d.staff;
        if (plugin.roles().roleOf(target) != null) isStaff = true;
        // staff may only act on staff whose role is LOWER than theirs (roles from /staff manage)
        if (isStaff && !p.hasPermission(Perms.TARGET_STAFF) && !plugin.roles().outranks(p.getUniqueId(), target)) {
            plugin.send(staff, "cannot-staff", ph);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------ ban / mute

    public boolean ban(CommandSender staff, UUID target, String name, String offence, String durKey) {
        return punish("ban", staff, target, name, offence, durKey);
    }

    public boolean mute(CommandSender staff, UUID target, String name, String offence, String durKey) {
        return punish("mute", staff, target, name, offence, durKey);
    }

    private boolean punish(String kind, CommandSender staff, UUID target, String name, String offence, String durKey) {
        Map<String, String> ph = new HashMap<>();
        ph.put("player", name);
        ph.put("offence", offence);
        ph.put("duration", durKey);
        ph.put("staff", staff.getName());

        ConfigurationSection off = plugin.getConfig().getConfigurationSection(Perms.section(kind) + "." + offence);
        if (off == null) {
            plugin.send(staff, "invalid-offence", ph);
            return false;
        }
        if (!off.getStringList("durations").contains(durKey) || Durations.millis(durKey) == 0) {
            plugin.send(staff, "invalid-duration", ph);
            return false;
        }
        if (!Perms.hasTier(staff, kind, offence, durKey)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        if (blocked(staff, target, name)) return false;

        PlayerData d = plugin.data().get(target, name);
        boolean isBan = kind.equals("ban");
        if (isBan ? d.isBanned() : d.isMuted()) {
            plugin.send(staff, isBan ? "already-banned" : "already-muted", ph);
            return false;
        }

        long now = System.currentTimeMillis();
        long len = Durations.millis(durKey);
        long expires = len < 0 ? -1 : now + len;
        String display = off.getString("display", offence);
        Punishment p = new Punishment(UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                isBan ? Punishment.BAN : Punishment.MUTE, offence, display, durKey, staff.getName(), now, expires);
        if (isBan) d.activeBan = p;
        else d.activeMute = p;
        d.history.add(p);
        plugin.data().save(d);

        ph.put("offence", display);
        ph.put("duration", Durations.label(durKey));
        plugin.notifyStaff(isBan ? "banned" : "muted", ph);
        plugin.staffLog().log(staff, isBan ? "BAN" : "MUTE", target, name, ph.get("offence") + " - " + ph.get("duration"));

        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            if (isBan) online.kick(banScreen(p));
            else plugin.send(online, "muted-target", ph);
        }
        return true;
    }

    /** Automatic ban (no ladder / permission checks), e.g. for logging out while frozen. */
    public boolean autoBan(UUID target, String name, String offenceId, String display, String durKey, String staffName) {
        PlayerData d = plugin.data().get(target, name);
        if (d.isBanned()) return false;
        long len = Durations.millis(durKey);
        if (len == 0) return false;
        long now = System.currentTimeMillis();
        Punishment p = new Punishment(UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                Punishment.BAN, offenceId, display, durKey, staffName, now, len < 0 ? -1 : now + len);
        d.activeBan = p;
        d.history.add(p);
        plugin.data().save(d);
        plugin.staffLog().logSystem(staffName, "AUTO_BAN", target, name, display + " - " + Durations.label(durKey));
        return true;
    }

    // ------------------------------------------------------------ warn / kick

    public static String cleanReason(String s) {
        String r = s == null ? "" : s.replaceAll("\\p{Cntrl}", "").trim();
        return r.length() > 100 ? r.substring(0, 100).trim() : r;
    }

    private String newId() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    /** Warn an ONLINE player. Recorded in their history. */
    public boolean warn(CommandSender staff, UUID target, String name, String reason) {
        Map<String, String> ph = new HashMap<>();
        ph.put("player", name);
        ph.put("staff", staff.getName());
        ph.put("reason", reason);
        if (!staff.hasPermission(Perms.WARN)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        if (blocked(staff, target, name)) return false;
        Player online = Bukkit.getPlayer(target);
        if (online == null) {
            plugin.send(staff, "target-offline", ph);
            return false;
        }
        PlayerData d = plugin.data().get(target, name);
        d.history.add(new Punishment(newId(), Punishment.WARN, "warn", reason, "-", staff.getName(),
                System.currentTimeMillis(), 0));
        plugin.data().save(d);

        plugin.notifyStaff("warned", ph);
        plugin.staffLog().log(staff, "WARN", target, name, reason);
        plugin.send(online, "warned-target", ph);
        online.showTitle(net.kyori.adventure.title.Title.title(
                Text.parse(plugin.getConfig().getString("warn.title", "<red><bold>WARNING")),
                Text.parse(plugin.getConfig().getString("warn.subtitle", "<gray>{reason}"), ph)));
        online.playSound(online.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 1f, 1f);
        return true;
    }

    /** Kick an ONLINE player with a reason. Recorded in their history. */
    public boolean kick(CommandSender staff, UUID target, String name, String reason) {
        Map<String, String> ph = new HashMap<>();
        ph.put("player", name);
        ph.put("staff", staff.getName());
        ph.put("reason", reason);
        if (!staff.hasPermission(Perms.KICK)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        if (blocked(staff, target, name)) return false;
        Player online = Bukkit.getPlayer(target);
        if (online == null) {
            plugin.send(staff, "target-offline", ph);
            return false;
        }
        PlayerData d = plugin.data().get(target, name);
        d.history.add(new Punishment(newId(), Punishment.KICK, "kick", reason, "-", staff.getName(),
                System.currentTimeMillis(), 0));
        plugin.data().save(d);

        plugin.notifyStaff("kicked", ph);
        plugin.staffLog().log(staff, "KICK", target, name, reason);
        List<Component> lines = new ArrayList<>();
        for (String l : plugin.getConfig().getStringList("kick.screen")) lines.add(Text.parse(l, ph));
        online.kick(Component.join(JoinConfiguration.newlines(), lines));
        return true;
    }

    // ------------------------------------------------------------ unban / unmute

    public boolean unban(CommandSender staff, UUID target, String name) {
        return lift(true, staff, target, name);
    }

    public boolean unmute(CommandSender staff, UUID target, String name) {
        return lift(false, staff, target, name);
    }

    private boolean lift(boolean ban, CommandSender staff, UUID target, String name) {
        Map<String, String> ph = new HashMap<>();
        ph.put("player", name);
        ph.put("staff", staff.getName());
        if (!staff.hasPermission(ban ? Perms.UNBAN : Perms.UNMUTE)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        PlayerData d = plugin.data().get(target, name);
        if (ban ? !d.isBanned() : !d.isMuted()) {
            plugin.send(staff, ban ? "not-banned" : "not-muted", ph);
            return false;
        }
        long now = System.currentTimeMillis();
        Punishment p = new Punishment(UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                ban ? Punishment.UNBAN : Punishment.UNMUTE, "-", "-", "-", staff.getName(), now, 0);
        if (ban) d.activeBan = null;
        else d.activeMute = null;
        d.history.add(p);
        plugin.data().save(d);
        plugin.notifyStaff(ban ? "unbanned" : "unmuted", ph);
        plugin.staffLog().log(staff, ban ? "UNBAN" : "UNMUTE", target, name, "");
        Player online = Bukkit.getPlayer(target);
        if (!ban && online != null) plugin.send(online, "unmuted-target", ph);
        return true;
    }

    // ------------------------------------------------------------ screens

    public Component banScreen(Punishment p) {
        Map<String, String> ph = new HashMap<>();
        ph.put("reason", p.offenceName);
        ph.put("duration", Durations.label(p.duration));
        ph.put("expires", p.expires < 0 ? "Never" : plugin.date(p.expires)
                + " (" + Durations.span(p.expires - System.currentTimeMillis()) + " left)");
        ph.put("id", p.id);
        ph.put("appeal", plugin.getConfig().getString("ban.appeal", ""));
        List<Component> lines = new ArrayList<>();
        for (String l : plugin.getConfig().getStringList("ban.screen")) lines.add(Text.parse(l, ph));
        return Component.join(JoinConfiguration.newlines(), lines);
    }
}
