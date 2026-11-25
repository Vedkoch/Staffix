// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.command;

import dev.staffix.Durations;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.data.Snapshot;
import dev.staffix.manager.PunishmentService;
import dev.staffix.menu.*;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

/** Executor + tab completer for every Staffix command. */
public final class StaffCommands implements CommandExecutor, TabCompleter {
    private final Staffix plugin;

    public StaffCommands(Staffix plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);

        if (name.equals("staffix")) {
            if (!s.hasPermission(Perms.ADMIN)) {
                plugin.send(s, "no-permission");
            } else if (a.length > 0 && a[0].equalsIgnoreCase("reload")) {
                plugin.reload();
                plugin.send(s, "reloaded");
            } else if (a.length > 1 && a[0].equalsIgnoreCase("discord") && a[1].equalsIgnoreCase("test")) {
                plugin.discord().test(s);
            } else if (a.length > 1 && a[0].equalsIgnoreCase("discord") && a[1].equalsIgnoreCase("board")) {
                plugin.leaderboard().pushNow();
                s.sendMessage(dev.staffix.Text.parse("<green>Leaderboard message is being updated in Discord."));
            } else {
                s.sendMessage(dev.staffix.Text.parse("<aqua>/staffix reload <gray>| <aqua>/staffix discord test <gray>| <aqua>/staffix discord board"));
            }
            return true;
        }

        // ---- reports
        if (name.equals("report")) {
            report(s, a);
            return true;
        }
        if (name.equals("reports")) {
            if (!(s instanceof Player p)) {
                plugin.send(s, "player-only");
            } else if (!p.hasPermission(Perms.REPORTS)) {
                deny(p);
            } else {
                new ReportsMenu(plugin, p).open();
            }
            return true;
        }

        // ---- weekly staff leaderboard
        if (name.equals("stafftop")) {
            if (!(s instanceof Player p)) {
                plugin.send(s, "player-only");
                return true;
            }
            if (!p.hasPermission(Perms.LEADERBOARD)) {
                deny(p);
                return true;
            }
            new LeaderboardMenu(plugin, p, null).open();
            return true;
        }

        // ---- staff chat
        if (name.equals("sc")) {
            if (!s.hasPermission(Perms.STAFFCHAT)) {
                deny(s);
            } else if (a.length == 0) {
                if (s instanceof Player p) plugin.send(p, plugin.staffChat().toggle(p) ? "sc-on" : "sc-off");
                else plugin.send(s, "player-only");
            } else {
                plugin.staffChat().send(s, String.join(" ", a));
            }
            return true;
        }

        // ---- /spawner history <player>
        if (name.equals("spawner")) {
            spawnerHistory(s, label, a);
            return true;
        }

        // ---- warn / kick
        if (name.equals("warn") || name.equals("kick")) {
            warnOrKick(s, name.equals("warn"), a);
            return true;
        }

        // ---- /staff manage (operators only)
        if (name.equals("staff") && a.length >= 1 && a[0].equalsIgnoreCase("manage")) {
            if (!(s instanceof Player p)) {
                plugin.send(s, "player-only");
                return true;
            }
            if (!p.isOp()) {
                plugin.send(p, "manage-denied");
                return true;
            }
            new RolesMenu(plugin, p).open();
            return true;
        }

        // ---- staff mode commands
        if (name.equals("spectator")) {
            if (!(s instanceof Player p)) {
                plugin.send(s, "player-only");
                return true;
            }
            if (!p.hasPermission(Perms.STAFFMODE)) {
                plugin.send(s, "no-permission");
                return true;
            }
            plugin.staffMode().toggleSpectator(p);
            return true;
        }
        if (name.equals("staff") && a.length >= 1 && a[0].equalsIgnoreCase("leave")) {
            if (!(s instanceof Player p)) {
                plugin.send(s, "player-only");
                return true;
            }
            if (!p.hasPermission(Perms.STAFFMODE)) {
                plugin.send(s, "no-permission");
                return true;
            }
            if (!plugin.staffMode().leave(p, true)) plugin.send(p, "staffmode-not");
            return true;
        }

        // ---- ban / mute: permission is per tier, so the base node is not required
        if (name.equals("staffban") || name.equals("staffmute")) {
            String kind = name.equals("staffban") ? "ban" : "mute";
            if (!Perms.canUse(s, plugin.getConfig(), kind)) {
                plugin.send(s, "no-permission");
                return true;
            }
            if (a.length < 3) {
                s.sendMessage(dev.staffix.Text.parse("<red>Usage: /" + label + " <player> <offence> <duration>"));
                s.sendMessage(dev.staffix.Text.parse("<gray>Offences: <white>" + String.join(", ", plugin.offenceIds(kind))));
                return true;
            }
            UUID u = resolve(s, a[0]);
            if (u == null) return true;
            String n = plugin.data().nameOf(u);
            if (kind.equals("ban")) plugin.punishments().ban(s, u, n, a[1].toLowerCase(Locale.ROOT), a[2].toLowerCase(Locale.ROOT));
            else plugin.punishments().mute(s, u, n, a[1].toLowerCase(Locale.ROOT), a[2].toLowerCase(Locale.ROOT));
            return true;
        }

        if (a.length < 1) {
            s.sendMessage(dev.staffix.Text.parse("<red>Usage: /" + label + " <player>"));
            return true;
        }
        UUID u = resolve(s, a[0]);
        if (u == null) return true;
        String n = plugin.data().nameOf(u);

        switch (name) {
            case "freeze" -> plugin.freeze().freeze(s, u, n);
            case "unfreeze" -> plugin.freeze().unfreeze(s, u, n);
            case "staffunban" -> plugin.punishments().unban(s, u, n);
            case "staffunmute" -> plugin.punishments().unmute(s, u, n);
            default -> openMenu(s, name, u, n);
        }
        return true;
    }

    /** /warn <player> <reason>   /kick <player> [reason] */
    private void warnOrKick(CommandSender s, boolean warn, String[] a) {
        if (!s.hasPermission(warn ? Perms.WARN : Perms.KICK)) {
            deny(s);
            return;
        }
        if (a.length < (warn ? 2 : 1)) {
            plugin.send(s, warn ? "warn-usage" : "kick-usage");
            return;
        }
        UUID u = resolve(s, a[0]);
        if (u == null) return;
        String n = plugin.data().nameOf(u);
        String reason = a.length >= 2
                ? PunishmentService.cleanReason(String.join(" ", Arrays.copyOfRange(a, 1, a.length))) : "";
        if (reason.isEmpty()) {
            if (warn) {
                plugin.send(s, "warn-usage");
                return;
            }
            reason = plugin.getConfig().getString("kick.default-reason", "Kicked by staff");
        }
        if (warn) plugin.punishments().warn(s, u, n, reason);
        else plugin.punishments().kick(s, u, n, reason);
    }

    /** /spawner history <player>   (also /spawnerhistory <player>) */
    private void spawnerHistory(CommandSender s, String label, String[] a) {
        if (!(s instanceof Player p)) {
            plugin.send(s, "player-only");
            return;
        }
        if (!p.hasPermission(Perms.SPAWNERS)) {
            deny(p);
            return;
        }
        String[] args = label.equalsIgnoreCase("spawnerhistory")
                ? Arrays.copyOf(new String[]{"history", a.length > 0 ? a[0] : ""}, a.length > 0 ? 2 : 1) : a;
        if (args.length < 2 || !args[0].equalsIgnoreCase("history")) {
            plugin.send(p, "spawner-usage");
            return;
        }
        UUID u = resolve(p, args[1]);
        if (u == null) return;
        HistoryMenus.spawners(plugin, p, u, plugin.data().nameOf(u), p::closeInventory).open();
    }

    /** /report <player> <reason> - any player may use it. */
    private void report(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            plugin.send(s, "player-only");
            return;
        }
        String reason = a.length < 2 ? "" : String.join(" ", Arrays.copyOfRange(a, 1, a.length))
                .replaceAll("\\p{Cntrl}", "").trim();
        if (a.length < 2 || reason.isEmpty()) {
            plugin.send(p, "report-usage");
            return;
        }
        UUID target = resolve(p, a[0]);
        if (target == null) return;
        String targetName = plugin.data().nameOf(target);
        Map<String, String> ph = new HashMap<>();
        ph.put("player", targetName);
        if (target.equals(p.getUniqueId())) {
            plugin.send(p, "report-self", ph);
            return;
        }
        int wait = plugin.reports().cooldownLeft(p.getUniqueId());
        if (wait > 0) {
            ph.put("seconds", String.valueOf(wait));
            plugin.send(p, "report-cooldown", ph);
            return;
        }
        if (plugin.reports().alreadyReported(p.getUniqueId(), target)) {
            plugin.send(p, "report-duplicate", ph);
            return;
        }
        int max = plugin.reports().maxReasonLength();
        if (reason.length() > max) reason = reason.substring(0, max).trim();

        plugin.reports().create(p.getUniqueId(), p.getName(), target, targetName, reason);
        ph.put("reporter", p.getName());
        ph.put("reason", reason);
        plugin.send(p, "report-sent", ph);
        plugin.notifyReports("report-alert", ph);
    }

    private void openMenu(CommandSender s, String name, UUID u, String n) {
        if (!(s instanceof Player p)) {
            plugin.send(s, "player-only");
            return;
        }
        switch (name) {
            case "staff", "punish" -> {
                if (!p.hasPermission(Perms.MENU)) deny(p);
                else new MainMenu(plugin, p, u, n).open();
            }
            case "transactions" -> {
                if (!p.hasPermission(Perms.TRANSACTIONS)) deny(p);
                else HistoryMenus.transactions(plugin, p, u, n, p::closeInventory).open();
            }
            case "alts" -> {
                if (!p.hasPermission(Perms.ALTS)) deny(p);
                else new AltsMenu(plugin, p, u, n).open();
            }
            case "punishhistory" -> {
                if (!p.hasPermission(Perms.HISTORY)) deny(p);
                else new HistoryMenu(plugin, p, u, n).open();
            }
            case "invsnap" -> {
                if (!p.hasPermission(Perms.SNAPSHOTS)) deny(p);
                else new SnapshotTypeMenu(plugin, p, u, n).open();
            }
            case "deathsnap" -> {
                if (!p.hasPermission(Perms.DEATHS)) deny(p);
                else new SnapshotListMenu(plugin, p, u, n, Snapshot.DEATH, p::closeInventory).open();
            }
            case "liveinv" -> {
                if (!p.hasPermission(Perms.LIVEINV)) {
                    deny(p);
                    return;
                }
                Player online = Bukkit.getPlayer(u);
                if (online == null) plugin.send(p, "target-offline", Map.of("player", n));
                else new LiveInventoryMenu(plugin, p, online).open();
            }
            default -> {
            }
        }
    }

    private void deny(CommandSender s) {
        plugin.send(s, "no-permission");
    }

    private UUID resolve(CommandSender s, String name) {
        UUID u = plugin.data().resolve(name);
        if (u == null) plugin.send(s, "player-not-found", Map.of("player", name));
        return u;
    }

    // ------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        if (name.equals("staffix")) {
            if (a.length == 1) return filter(List.of("reload", "discord"), a[0]);
            if (a.length == 2 && a[0].equalsIgnoreCase("discord")) return filter(List.of("test", "board"), a[1]);
            return List.of();
        }
        if (name.equals("spawner")) {
            if (a.length == 1) return filter(List.of("history"), a[0]);
            if (a.length == 2 && a[0].equalsIgnoreCase("history")) {
                Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                names.addAll(plugin.data().knownNames());
                return filter(new ArrayList<>(names), a[1]);
            }
            return List.of();
        }
        if (name.equals("spectator") || name.equals("reports") || name.equals("sc") || name.equals("stafftop")) return List.of();

        if (a.length == 1) {
            Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            names.addAll(plugin.data().knownNames());
            if (name.equals("staff") && s.hasPermission(Perms.STAFFMODE)) names.add("leave");
            if (name.equals("staff") && s.isOp()) names.add("manage");
            return filter(new ArrayList<>(names), a[0]);
        }
        if (name.equals("staffban") || name.equals("staffmute")) {
            String kind = name.equals("staffban") ? "ban" : "mute";
            if (a.length == 2) {
                List<String> out = new ArrayList<>();
                for (String off : plugin.offenceIds(kind)) {
                    if (Perms.hasAnyTier(s, plugin.getConfig(), kind, off)) out.add(off);
                }
                return filter(out, a[1]);
            }
            if (a.length == 3) {
                ConfigurationSection sec = plugin.getConfig()
                        .getConfigurationSection(Perms.section(kind) + "." + a[1].toLowerCase(Locale.ROOT));
                List<String> out = new ArrayList<>();
                if (sec != null) {
                    for (String d : sec.getStringList("durations")) {
                        if (Perms.hasTier(s, kind, a[1].toLowerCase(Locale.ROOT), d) && Durations.millis(d) != 0) out.add(d);
                    }
                }
                return filter(out, a[2]);
            }
        }
        return List.of();
    }

    private List<String> filter(List<String> in, String prefix) {
        List<String> out = new ArrayList<>();
        for (String x : in) if (x.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) out.add(x);
        return out;
    }
}
