// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

import java.util.*;

/**
 * Every permission node, registered with default = OP (so only operators have them).
 * Give them to normal players through LuckPerms. Tiers are generated from config.yml:
 *   staffix.ban.<offence>.<duration>    staffix.mute.<offence>.<duration>
 */
public final class Perms {
    public static final String MENU = "staffix.menu";
    public static final String ALTS = "staffix.alts";
    public static final String ALTS_IP = "staffix.alts.ip";
    public static final String FREEZE = "staffix.freeze";
    public static final String UNFREEZE = "staffix.unfreeze";
    public static final String BAN = "staffix.ban";
    public static final String MUTE = "staffix.mute";
    public static final String UNBAN = "staffix.unban";
    public static final String UNMUTE = "staffix.unmute";
    public static final String HISTORY = "staffix.history";
    public static final String SNAPSHOTS = "staffix.snapshots";
    public static final String DEATHS = "staffix.deathsnapshots";
    public static final String LIVEINV = "staffix.liveinv";
    public static final String LIVEINV_CLEAR = "staffix.liveinv.clear";
    public static final String ENDERCHEST = "staffix.enderchest";
    public static final String SNAPSHOT_RESTORE = "staffix.snapshots.restore";
    public static final String REPORTS = "staffix.reports";
    public static final String LEADERBOARD = "staffix.leaderboard";
    public static final String STAFFCHAT = "staffix.staffchat";
    public static final String CHATLOG = "staffix.chatlog";
    public static final String CMDLOG = "staffix.cmdlog";
    public static final String TRANSACTIONS = "staffix.transactions";
    public static final String SPAWNERS = "staffix.spawners";
    public static final String WARN = "staffix.warn";
    public static final String KICK = "staffix.kick";
    public static final String STAFFMODE = "staffix.staffmode";
    public static final String STAFFMODE_BYPASS = "staffix.staffmode.commandbypass";
    public static final String HOMES = "staffix.homes";
    public static final String VAULT = "staffix.vault";
    public static final String NOTIFY = "staffix.notify";
    public static final String TARGET_STAFF = "staffix.target.staff";
    public static final String EXEMPT = "staffix.exempt";
    public static final String ADMIN = "staffix.admin";

    private static final List<String> STATIC = List.of(MENU, ALTS, ALTS_IP, FREEZE, UNFREEZE, BAN, MUTE, UNBAN,
            UNMUTE, HISTORY, SNAPSHOTS, DEATHS, LIVEINV, LIVEINV_CLEAR, ENDERCHEST, SNAPSHOT_RESTORE, REPORTS, WARN, KICK, STAFFCHAT, LEADERBOARD, CHATLOG, CMDLOG, TRANSACTIONS, SPAWNERS, STAFFMODE, HOMES, VAULT, NOTIFY, TARGET_STAFF, ADMIN);

    private static final Set<String> registered = new HashSet<>();

    private Perms() {}

    public static String tier(String kind, String offence, String duration) {
        return "staffix." + kind + "." + offence + "." + duration;
    }

    /** kind = "ban" or "mute" */
    public static boolean hasTier(CommandSender s, String kind, String offence, String duration) {
        return s.hasPermission(tier(kind, offence, duration));
    }

    public static boolean hasAnyTier(CommandSender s, FileConfiguration cfg, String kind, String offence) {
        ConfigurationSection sec = cfg.getConfigurationSection(section(kind) + "." + offence);
        if (sec == null) return false;
        for (String d : sec.getStringList("durations")) if (hasTier(s, kind, offence, d)) return true;
        return false;
    }

    /** True if the sender may open the ban/mute menus at all (base node or any single tier). */
    public static boolean canUse(CommandSender s, FileConfiguration cfg, String kind) {
        if (s.hasPermission("staffix." + kind)) return true;
        ConfigurationSection sec = cfg.getConfigurationSection(section(kind));
        if (sec == null) return false;
        for (String off : sec.getKeys(false)) if (hasAnyTier(s, cfg, kind, off)) return true;
        return false;
    }

    public static String section(String kind) {
        return kind.equals("ban") ? "bans" : "mutes";
    }

    public static void registerAll(Staffix plugin) {
        PluginManager pm = plugin.getServer().getPluginManager();
        for (String n : registered) {
            Permission p = pm.getPermission(n);
            if (p != null) pm.removePermission(p);
        }
        registered.clear();

        Map<String, Boolean> all = new LinkedHashMap<>();
        for (String n : STATIC) {
            add(pm, n, PermissionDefault.OP, null);
            all.put(n, true);
        }
        // exempt is NOT op by default: owners/admins must be given it explicitly (or use config exempt-players)
        add(pm, EXEMPT, PermissionDefault.FALSE, null);
        all.put(EXEMPT, true);
        // lets someone use ANY command while in staff mode - never granted automatically, not part of staffix.*
        add(pm, STAFFMODE_BYPASS, PermissionDefault.FALSE, null);

        FileConfiguration cfg = plugin.getConfig();
        for (String kind : new String[]{"ban", "mute"}) {
            Map<String, Boolean> kindChildren = new LinkedHashMap<>();
            kindChildren.put("staffix." + kind, true);
            ConfigurationSection sec = cfg.getConfigurationSection(section(kind));
            if (sec != null) {
                for (String off : sec.getKeys(false)) {
                    Map<String, Boolean> offChildren = new LinkedHashMap<>();
                    for (String dur : sec.getStringList(off + ".durations")) {
                        String node = tier(kind, off, dur);
                        add(pm, node, PermissionDefault.OP, null);
                        offChildren.put(node, true);
                    }
                    String wild = "staffix." + kind + "." + off + ".*";
                    add(pm, wild, PermissionDefault.OP, offChildren);
                    kindChildren.put(wild, true);
                }
            }
            add(pm, "staffix." + kind + ".*", PermissionDefault.OP, kindChildren);
            all.put("staffix." + kind + ".*", true);
        }
        add(pm, "staffix.*", PermissionDefault.OP, all);
    }

    private static void add(PluginManager pm, String node, PermissionDefault def, Map<String, Boolean> children) {
        Permission old = pm.getPermission(node);
        if (old != null) pm.removePermission(old);
        pm.addPermission(new Permission(node, null, def, children));
        registered.add(node);
    }
}
