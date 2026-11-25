// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

public final class FreezeManager {
    private final Staffix plugin;
    private BukkitTask task;

    public FreezeManager(Staffix plugin) {
        this.plugin = plugin;
    }

    public boolean isFrozen(UUID u) {
        return plugin.data().get(u).frozen;
    }

    /** Re-send the "you are frozen" title on a timer so it stays on screen. */
    public void start() {
        stop();
        long ticks = Math.max(10, plugin.getConfig().getLong("freeze.repeat-ticks", 40));
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (isFrozen(p.getUniqueId())) showTitle(p);
            }
        }, ticks, ticks);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }

    public void showTitle(Player p) {
        Component title = Text.parse(plugin.getConfig().getString("freeze.title", "<red>You are frozen"));
        Component sub = Text.parse(plugin.getConfig().getString("freeze.subtitle", ""));
        p.showTitle(Title.title(title, sub,
                Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofMillis(500))));
    }

    public boolean freeze(CommandSender staff, UUID target, String name) {
        Map<String, String> ph = Map.of("player", name, "staff", staff.getName());
        if (!staff.hasPermission(Perms.FREEZE)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        if (plugin.punishments().blocked(staff, target, name)) return false;
        PlayerData d = plugin.data().get(target, name);
        d.frozen = true;
        plugin.data().save(d);
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            showTitle(online);
            plugin.send(online, "frozen-target", ph);
        }
        plugin.notifyStaff("frozen-staff", ph);
        plugin.staffLog().log(staff, "FREEZE", target, name, "");
        return true;
    }

    public boolean unfreeze(CommandSender staff, UUID target, String name) {
        Map<String, String> ph = Map.of("player", name, "staff", staff.getName());
        if (!staff.hasPermission(Perms.UNFREEZE)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        PlayerData d = plugin.data().get(target, name);
        d.frozen = false;
        plugin.data().save(d);
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            online.clearTitle();
            plugin.send(online, "unfrozen-target", ph);
        }
        plugin.notifyStaff("unfrozen-staff", ph);
        plugin.staffLog().log(staff, "UNFREEZE", target, name, "");
        return true;
    }

    public boolean toggle(CommandSender staff, UUID target, String name) {
        return isFrozen(target) ? unfreeze(staff, target, name) : freeze(staff, target, name);
    }
}
