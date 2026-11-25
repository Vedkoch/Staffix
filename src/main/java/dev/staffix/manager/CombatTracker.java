// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Staffix;
import dev.staffix.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Minimal combat log. Only player-vs-player hits start it. A small countdown is shown in the centre of the
 * screen (no boss bar). Logging out while it runs counts as a death.
 */
public final class CombatTracker {
    private final Staffix plugin;
    private final Map<UUID, Long> until = new ConcurrentHashMap<>();
    private final Set<UUID> shown = ConcurrentHashMap.newKeySet();
    private final Set<UUID> logout = ConcurrentHashMap.newKeySet();

    public CombatTracker(Staffix plugin) {
        this.plugin = plugin;
    }

    private int seconds() {
        return Math.max(1, plugin.getConfig().getInt("combat.seconds", 20));
    }

    public void mark(Player p) {
        until.put(p.getUniqueId(), System.currentTimeMillis() + seconds() * 1000L);
    }

    /** Whole seconds left, 0 when not in combat. */
    public int remaining(Player p) {
        Long t = until.get(p.getUniqueId());
        if (t == null) return 0;
        long ms = t - System.currentTimeMillis();
        return ms <= 0 ? 0 : (int) Math.ceil(ms / 1000.0);
    }

    public boolean inCombat(Player p) {
        return remaining(p) > 0;
    }

    public void clear(UUID u) {
        until.remove(u);
        shown.remove(u);
    }

    /** Leave combat right now (e.g. after a kill) and show the "safe" message. */
    public void release(Player p) {
        UUID u = p.getUniqueId();
        boolean was = inCombat(p);
        until.remove(u);
        if ((shown.remove(u) || was) && !plugin.freeze().isFrozen(u)) {
            show(p, plugin.getConfig().getString("combat.ended", "<green>\u2714 <gray>safe"), 0, 2000);
        }
    }

    // ------------------------------------------------------------ combat logout

    public void markLogout(UUID u) {
        logout.add(u);
    }

    public boolean logoutPending(UUID u) {
        return logout.contains(u);
    }

    public boolean consumeLogout(UUID u) {
        return logout.remove(u);
    }

    // ------------------------------------------------------------ display (runs once per second)

    public void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            int left = remaining(p);
            UUID u = p.getUniqueId();
            if (left > 0) {
                shown.add(u);
                if (!plugin.freeze().isFrozen(u)) {
                    show(p, plugin.getConfig().getString("combat.format", "<red>⚔ <gray>{time}s"), left, 1100);
                }
            } else if (shown.remove(u)) {
                until.remove(u);
                if (!plugin.freeze().isFrozen(u)) {
                    show(p, plugin.getConfig().getString("combat.ended", "<green>✔ <gray>safe"), 0, 2000);
                }
            }
        }
    }

    private void show(Player p, String format, int time, long millis) {
        Component text = Text.parse(format, Map.of("time", String.valueOf(time)));
        if ("ACTIONBAR".equalsIgnoreCase(plugin.getConfig().getString("combat.display", "ACTIONBAR"))) {
            p.sendActionBar(text);
        } else {
            p.showTitle(Title.title(Component.empty(), text,
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(millis), Duration.ZERO)));
        }
    }
}
