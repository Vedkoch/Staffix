// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** /sc <message> sends one message to staff; /sc alone toggles staff chat so normal chat goes to staff only. */
public final class StaffChat implements Listener {
    private final Staffix plugin;
    private final Set<UUID> toggled = ConcurrentHashMap.newKeySet();

    public StaffChat(Staffix plugin) {
        this.plugin = plugin;
    }

    /** @return true if staff chat is now ON for this player */
    public boolean toggle(Player p) {
        if (toggled.remove(p.getUniqueId())) return false;
        toggled.add(p.getUniqueId());
        return true;
    }

    public void send(CommandSender from, String message) {
        Component c = Text.parse(plugin.getConfig().getString("staffchat.format",
                "<dark_red>[SC] <gray>{player}<dark_gray>: <white>{message}"),
                Map.of("player", from.getName(), "message", message));
        for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission(Perms.STAFFCHAT)) p.sendMessage(c);
        Bukkit.getConsoleSender().sendMessage(c);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        final Player p = e.getPlayer();
        if (!toggled.contains(p.getUniqueId())) return;
        if (!p.hasPermission(Perms.STAFFCHAT)) {
            toggled.remove(p.getUniqueId());
            return;
        }
        e.setCancelled(true);
        final String text = Text.plain(e.message()).trim();
        if (!text.isEmpty()) plugin.runLater(() -> send(p, text));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        toggled.remove(e.getPlayer().getUniqueId());
    }
}
