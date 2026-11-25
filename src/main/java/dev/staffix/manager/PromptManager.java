// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Staffix;
import dev.staffix.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** "Type it in chat" input for menus (role names, reasons, player names). The next chat line is swallowed. */
public final class PromptManager implements Listener {
    private record Prompt(Consumer<String> done, Runnable cancelled, long expires) {}

    private final Staffix plugin;
    private final Map<UUID, Prompt> pending = new ConcurrentHashMap<>();

    public PromptManager(Staffix plugin) {
        this.plugin = plugin;
    }

    /**
     * @param messageKey message from config.yml telling the player what to type
     * @param done       runs on the main thread with the typed text
     * @param cancelled  runs if they type "cancel" or take too long (may be null)
     */
    public void ask(Player p, String messageKey, Map<String, String> ph, Consumer<String> done, Runnable cancelled) {
        p.closeInventory();
        pending.put(p.getUniqueId(), new Prompt(done, cancelled, System.currentTimeMillis() + 60_000L));
        plugin.send(p, messageKey, ph);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Prompt pr = pending.remove(e.getPlayer().getUniqueId());
        if (pr == null) return;
        e.setCancelled(true);
        final Player p = e.getPlayer();
        final String text = Text.plain(e.message()).replaceAll("\\p{Cntrl}", "").trim();
        plugin.runLater(() -> {
            if (!p.isOnline()) return;
            if (System.currentTimeMillis() > pr.expires()) {
                plugin.send(p, "prompt-expired");
            } else if (text.isEmpty() || text.equalsIgnoreCase("cancel")) {
                plugin.send(p, "prompt-cancelled");
            } else {
                pr.done().accept(text);
                return;
            }
            if (pr.cancelled() != null) pr.cancelled().run();
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
    }
}
