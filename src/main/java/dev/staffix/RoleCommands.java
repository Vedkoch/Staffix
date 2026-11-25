// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The commands / panel buttons a role can be given in /staff manage, and the permission nodes behind each. */
public final class RoleCommands {
    private RoleCommands() {}

    public record Entry(String id, String label, String command, Material icon, String desc, List<String> nodes) {}

    private static Entry e(String id, String label, String command, Material icon, String desc, String... nodes) {
        return new Entry(id, label, command, icon, desc, List.of(nodes));
    }

    public static final List<Entry> ALL = List.of(
            e("panel", "Staff panel", "/punish /staff", Material.COMPASS, "Open the control panel of a player.", Perms.MENU),
            e("warn", "Warn", "/warn", Material.DIAMOND_PICKAXE, "Warn a player.", Perms.WARN),
            e("kick", "Kick", "/kick", Material.DIAMOND_HOE, "Kick a player with a reason.", Perms.KICK),
            e("freeze", "Freeze / Unfreeze", "/freeze /unfreeze", Material.SOUL_TORCH, "Freeze players for a check.", Perms.FREEZE, Perms.UNFREEZE),
            e("ban", "Ban", "/staffban", Material.NETHERITE_SWORD, "Ban with every offence and duration.", "staffix.ban.*"),
            e("mute", "Mute", "/staffmute", Material.NETHERITE_AXE, "Mute with every offence and duration.", "staffix.mute.*"),
            e("unban", "Unban", "/staffunban", Material.TOTEM_OF_UNDYING, "Lift bans.", Perms.UNBAN),
            e("unmute", "Unmute", "/staffunmute", Material.SHIELD, "Lift mutes.", Perms.UNMUTE),
            e("history", "Punishment history", "/punishhistory", Material.BOOK, "See bans, mutes, warns and kicks.", Perms.HISTORY),
            e("alts", "Alts / IPs", "/alts", Material.ANVIL, "See linked accounts and IPs.", Perms.ALTS, Perms.ALTS_IP),
            e("snapshots", "Inventory snapshots", "/invsnap", Material.CLOCK, "View join / quit / periodic snapshots.", Perms.SNAPSHOTS),
            e("deaths", "Death snapshots", "/deathsnap", Material.SKELETON_SKULL, "View death snapshots.", Perms.DEATHS),
            e("restore", "Restore snapshots", "snapshot restore", Material.LIME_DYE, "Give an inventory snapshot back.", Perms.SNAPSHOT_RESTORE),
            e("liveinv", "Live inventory", "/liveinv", Material.CHEST, "View and take items from a live inventory.", Perms.LIVEINV),
            e("liveinv-clear", "Clear inventory", "live inventory", Material.LAVA_BUCKET, "Clear a live inventory or ender chest.", Perms.LIVEINV_CLEAR),
            e("enderchest", "Ender chest", "panel button", Material.ENDER_CHEST, "Open a live ender chest.", Perms.ENDERCHEST),
            e("staffmode", "Staff mode", "panel button", Material.ENDER_PEARL, "Teleport to a player in staff mode.", Perms.STAFFMODE),
            e("homes", "Homes", "panel button", Material.OAK_DOOR, "Run the homes command for a player.", Perms.HOMES),
            e("vault", "Vault", "panel button", Material.SHULKER_BOX, "Run the vault command for a player.", Perms.VAULT),
            e("reports", "Reports", "/reports", Material.WRITABLE_BOOK, "See, review and read the report history.", Perms.REPORTS),
            e("staffchat", "Staff chat", "/sc", Material.SPYGLASS, "Talk in the private staff chat.", Perms.STAFFCHAT),
            e("leaderboard", "Staff leaderboard", "/stafftop", Material.GOLD_INGOT, "See the weekly staff leaderboard.", Perms.LEADERBOARD),
            e("chatlog", "Chat history", "panel button", Material.OAK_SIGN, "Last 50 messages of a player.", Perms.CHATLOG),
            e("cmdlog", "Command history", "panel button", Material.COMMAND_BLOCK, "Last 50 commands of a player.", Perms.CMDLOG),
            e("transactions", "Transactions", "/transactions", Material.EMERALD, "A player's shop, auction, coinflip and order history.", Perms.TRANSACTIONS),
            e("spawners", "Spawner history", "/spawner history", Material.SPAWNER, "Where a player broke and placed spawners.", Perms.SPAWNERS),
            e("notify", "Staff alerts", "chat alerts", Material.BELL, "Receive punishment and freeze alerts.", Perms.NOTIFY));

    public static Entry get(String id) {
        for (Entry x : ALL) if (x.id().equals(id)) return x;
        return null;
    }

    /** Every permission node behind a set of catalog ids. */
    public static Set<String> nodes(Collection<String> ids) {
        Set<String> out = new LinkedHashSet<>();
        for (String id : ids) {
            Entry x = get(id);
            if (x != null) out.addAll(x.nodes());
        }
        return out;
    }

    public static List<String> allIds() {
        List<String> out = new ArrayList<>();
        for (Entry x : ALL) out.add(x.id());
        return out;
    }
}
