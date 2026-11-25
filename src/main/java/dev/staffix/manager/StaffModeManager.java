// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Durations;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Staff mode: teleport to a player as an invulnerable, flying, visible observer who cannot build,
 * break, fight or use normal commands. Remembers where the staff member came from.
 */
public final class StaffModeManager {

    private static final class State {
        Location origin;
        GameMode mode;
        boolean allowFlight;
        boolean flying;
        boolean invulnerable;
    }

    private final Staffix plugin;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private final Map<UUID, Long> since = new ConcurrentHashMap<>();
    private final Map<UUID, Long> spectatingSince = new ConcurrentHashMap<>();

    public StaffModeManager(Staffix plugin) {
        this.plugin = plugin;
    }

    public boolean isActive(Player p) {
        return states.containsKey(p.getUniqueId());
    }

    /** Enter staff mode (if not already in it) and teleport next to the target. */
    public boolean enter(Player staff, Player target) {
        Map<String, String> ph = Map.of("player", target.getName(), "staff", staff.getName());
        if (!staff.hasPermission(Perms.STAFFMODE)) {
            plugin.send(staff, "no-permission", ph);
            return false;
        }
        if (staff.getUniqueId().equals(target.getUniqueId())) {
            plugin.send(staff, "cannot-self", ph);
            return false;
        }
        boolean first = !states.containsKey(staff.getUniqueId());
        if (first) {
            since.put(staff.getUniqueId(), System.currentTimeMillis());
            State st = new State();
            st.origin = staff.getLocation().clone();
            st.mode = staff.getGameMode();
            st.allowFlight = staff.getAllowFlight();
            st.flying = staff.isFlying();
            st.invulnerable = staff.isInvulnerable();
            states.put(staff.getUniqueId(), st);
        }
        staff.setGameMode(GameMode.ADVENTURE);   // adventure = cannot break/place by default (also enforced in the listener)
        staff.setInvulnerable(true);              // god mode
        staff.setAllowFlight(true);
        staff.teleport(target.getLocation());
        staff.setFlying(true);
        plugin.send(staff, "staffmode-entered", ph);
        if (first) plugin.staffLog().log(staff, "STAFFMODE_ON", target.getUniqueId(), target.getName(), "Teleported to " + target.getName());
        return true;
    }

    /** Leave staff mode and go back to where staff mode was entered. */
    public boolean leave(Player staff, boolean teleportBack) {
        State st = states.remove(staff.getUniqueId());
        if (st == null) return false;
        staff.setGameMode(st.mode);
        staff.setInvulnerable(st.invulnerable);
        staff.setAllowFlight(st.allowFlight || st.mode == GameMode.CREATIVE || st.mode == GameMode.SPECTATOR);
        staff.setFlying(st.flying && staff.getAllowFlight());
        if (teleportBack && st.origin != null && st.origin.getWorld() != null) staff.teleport(st.origin);
        plugin.send(staff, "staffmode-left");
        endSpectate(staff);
        Long start = since.remove(staff.getUniqueId());
        plugin.staffLog().log(staff, "STAFFMODE_OFF", null, "-",
                start == null ? "" : "Time in staff mode: " + Durations.span(System.currentTimeMillis() - start));
        return true;
    }

    /** /spectator: switch between spectator mode and normal staff mode. */
    public void toggleSpectator(Player p) {
        if (!isActive(p)) {
            plugin.send(p, "staffmode-required");
            return;
        }
        if (p.getGameMode() == GameMode.SPECTATOR) {
            p.setGameMode(GameMode.ADVENTURE);
            p.setAllowFlight(true);
            p.setFlying(true);
            plugin.send(p, "staffmode-spectator-off");
            endSpectate(p);
        } else {
            p.setGameMode(GameMode.SPECTATOR);
            plugin.send(p, "staffmode-spectator-on");
            spectatingSince.put(p.getUniqueId(), System.currentTimeMillis());
            plugin.staffLog().log(p, "SPECTATE_ON", null, "-", "");
        }
    }

    private void endSpectate(Player p) {
        Long start = spectatingSince.remove(p.getUniqueId());
        if (start != null) {
            plugin.staffLog().log(p, "SPECTATE_OFF", null, "-",
                    "Time in spectator: " + Durations.span(System.currentTimeMillis() - start));
        }
    }

    /** Called on plugin disable so nobody stays stuck in staff mode. */
    public void leaveAll() {
        for (UUID u : new ArrayList<>(states.keySet())) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) leave(p, true);
        }
        states.clear();
    }
}
