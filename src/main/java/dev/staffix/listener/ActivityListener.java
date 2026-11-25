// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.listener;

import dev.staffix.Staffix;
import dev.staffix.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Records the last 50 messages (normal chat + private messages) and the last 50 commands of every player. */
public final class ActivityListener implements Listener {
    private final Staffix plugin;

    public ActivityListener(Staffix plugin) {
        this.plugin = plugin;
    }

    /** Only messages that really went out: muted, prompt and staff-chat messages are cancelled and skipped. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        plugin.activity().addChat(e.getPlayer().getUniqueId(), Text.plain(e.message()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        String msg = e.getMessage();
        if (msg.length() < 2) return;
        String[] parts = msg.substring(1).split("\\s+");
        String label = parts[0].toLowerCase(Locale.ROOT);
        if (label.contains(":")) label = label.substring(label.indexOf(':') + 1);

        List<String> hidden = plugin.getConfig().getStringList("activity.hidden-commands");
        if (hidden.contains(label)) {
            plugin.activity().addCommand(p.getUniqueId(), "/" + label + " ***");
            return;
        }
        plugin.activity().addCommand(p.getUniqueId(), msg);

        if (plugin.getConfig().getStringList("activity.private-message-commands").contains(label) && parts.length >= 3) {
            plugin.activity().addChat(p.getUniqueId(),
                    "[PM \u2192 " + parts[1] + "] " + String.join(" ", Arrays.copyOfRange(parts, 2, parts.length)));
        } else if (plugin.getConfig().getStringList("activity.reply-commands").contains(label) && parts.length >= 2) {
            plugin.activity().addChat(p.getUniqueId(),
                    "[PM reply] " + String.join(" ", Arrays.copyOfRange(parts, 1, parts.length)));
        }
    }
}
