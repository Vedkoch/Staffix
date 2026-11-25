// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.data.Snapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

/** /staff <player> - the control panel. Buttons you may not use are hidden (or locked barriers if hide-locked-buttons is false). */
public final class MainMenu extends TargetMenu {

    public MainMenu(Staffix plugin, Player viewer, UUID target, String targetName) {
        super(plugin, viewer, target, targetName);
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("main.title", ph());
    }

    private void button(String key, boolean allowed, Runnable action) {
        String path = "main.items." + key;
        Map<String, String> ph = ph();
        int slot = plugin.menus().slot(path, 0);
        if (allowed) set(slot, plugin.menus().item(path, ph), e -> action.run());
        else if (!plugin.getConfig().getBoolean("hide-locked-buttons", true)) set(slot, plugin.menus().locked(path, ph));
    }

    @Override
    protected void build() {
        fillFrame();
        Map<String, String> ph = ph();
        var cfg = plugin.getConfig();

        set(plugin.menus().slot("main.items.info", 4),
                plugin.menus().item("main.items.info", ph, Bukkit.getOfflinePlayer(target)));

        button("alts", viewer.hasPermission(Perms.ALTS), () -> go(new AltsMenu(plugin, viewer, target, targetName)));

        button("chatlog", viewer.hasPermission(Perms.CHATLOG),
                () -> go(new LogMenu(plugin, viewer, "logs.chat.title", ph(),
                        LogLines.activity(plugin, plugin.activity().chat(target), false), this::backToMain)));
        button("cmdlog", viewer.hasPermission(Perms.CMDLOG),
                () -> go(new LogMenu(plugin, viewer, "logs.commands.title", ph(),
                        LogLines.activity(plugin, plugin.activity().commands(target), true), this::backToMain)));
        button("transactions", viewer.hasPermission(Perms.TRANSACTIONS),
                () -> go(HistoryMenus.transactions(plugin, viewer, target, targetName, this::backToMain)));
        button("spawners", viewer.hasPermission(Perms.SPAWNERS),
                () -> go(HistoryMenus.spawners(plugin, viewer, target, targetName, this::backToMain)));
        button("warn", viewer.hasPermission(Perms.WARN),
                () -> go(new ReasonMenu(plugin, viewer, target, targetName, "warn")));
        button("kick", viewer.hasPermission(Perms.KICK),
                () -> go(new ReasonMenu(plugin, viewer, target, targetName, "kick")));

        boolean frozen = data().frozen;
        button(frozen ? "unfreeze" : "freeze", viewer.hasPermission(frozen ? Perms.UNFREEZE : Perms.FREEZE), () -> {
            plugin.freeze().toggle(viewer, target, targetName);
            refresh();
        });

        button("ban", Perms.canUse(viewer, cfg, "ban"),
                () -> go(new OffenceMenu(plugin, viewer, target, targetName, "ban")));
        button("mute", Perms.canUse(viewer, cfg, "mute"),
                () -> go(new OffenceMenu(plugin, viewer, target, targetName, "mute")));

        button("unban", viewer.hasPermission(Perms.UNBAN), () -> {
            plugin.punishments().unban(viewer, target, targetName);
            refresh();
        });
        button("unmute", viewer.hasPermission(Perms.UNMUTE), () -> {
            plugin.punishments().unmute(viewer, target, targetName);
            refresh();
        });

        button("history", viewer.hasPermission(Perms.HISTORY),
                () -> go(new HistoryMenu(plugin, viewer, target, targetName)));
        button("snapshots", viewer.hasPermission(Perms.SNAPSHOTS),
                () -> go(new SnapshotTypeMenu(plugin, viewer, target, targetName)));
        button("deaths", viewer.hasPermission(Perms.DEATHS),
                () -> go(new SnapshotListMenu(plugin, viewer, target, targetName, Snapshot.DEATH,
                        () -> go(new MainMenu(plugin, viewer, target, targetName)))));
        button("liveinv", viewer.hasPermission(Perms.LIVEINV), () -> {
            Player online = Bukkit.getPlayer(target);
            if (online == null) {
                plugin.send(viewer, "target-offline", Map.of("player", targetName));
                return;
            }
            go(new LiveInventoryMenu(plugin, viewer, online));
        });

        button("homes", viewer.hasPermission(Perms.HOMES), () -> runExternal("external-commands.homes"));
        button("vault", viewer.hasPermission(Perms.VAULT), () -> runExternal("external-commands.vault"));
        button("staffmode", viewer.hasPermission(Perms.STAFFMODE), () -> {
            Player online = Bukkit.getPlayer(target);
            if (online == null) {
                plugin.send(viewer, "target-offline", Map.of("player", targetName));
                return;
            }
            viewer.closeInventory();
            plugin.runLater(() -> plugin.staffMode().enter(viewer, online));
        });

        button("echest", viewer.hasPermission(Perms.ENDERCHEST), () -> {
            Player online = Bukkit.getPlayer(target);
            if (online == null) {
                plugin.send(viewer, "target-offline", Map.of("player", targetName));
                return;
            }
            go(new LiveEnderChestMenu(plugin, viewer, online));
        });

        button("reports", viewer.hasPermission(Perms.REPORTS),
                () -> go(new PlayerReportsMenu(plugin, viewer, target, targetName)));

        closeButton();
    }

    /** Close the menu and run the configured command (from config.yml) as the staff member. */
    private void runExternal(String path) {
        String template = plugin.getConfig().getString(path, "");
        if (template.isBlank()) return;
        String cmd = template.replace("{player}", targetName).replace("{uuid}", target.toString());
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        final String run = cmd;
        viewer.closeInventory();
        plugin.runLater(() -> Bukkit.dispatchCommand(viewer, run));
    }
}
