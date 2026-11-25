// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.data.Snapshot;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Captures, stores (data/snapshots/<uuid>.yml) and decodes inventory snapshots. */
public final class SnapshotManager {
    private final Staffix plugin;
    private final File dir;
    private final Map<UUID, List<Snapshot>> cache = new ConcurrentHashMap<>();

    public SnapshotManager(Staffix plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "data/snapshots");
        dir.mkdirs();
    }

    // ------------------------------------------------------------ capture

    public Snapshot capture(Player p, String type) {
        Snapshot s = new Snapshot();
        s.type = type;
        s.time = System.currentTimeMillis();
        Location l = p.getLocation();
        s.world = l.getWorld() == null ? "?" : l.getWorld().getName();
        s.x = l.getX();
        s.y = l.getY();
        s.z = l.getZ();
        s.level = p.getLevel();
        s.health = p.getHealth();
        ItemStack[] contents = p.getInventory().getContents();
        ItemStack[] safe = new ItemStack[41];
        for (int i = 0; i < 41; i++) {
            ItemStack it = i < contents.length ? contents[i] : null;
            safe[i] = it == null ? new ItemStack(Material.AIR) : it;
        }
        s.inventory = Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(safe));
        return s;
    }

    /** Capture + store. Must be called on the main thread. */
    public void take(Player p, String type) {
        add(p.getUniqueId(), capture(p, type));
    }

    public void takeDeath(Player p, String reason, String killer, boolean combat) {
        Snapshot s = capture(p, Snapshot.DEATH);
        s.death = true;
        s.reason = reason;
        s.killer = killer;
        s.combat = combat;
        s.ping = p.getPing();
        int sum = 0, n = 0;
        for (Player o : Bukkit.getOnlinePlayers()) {
            sum += o.getPing();
            n++;
        }
        s.avgPing = n == 0 ? 0 : Math.round((float) sum / n);
        double[] tps = Bukkit.getTPS();
        s.tps1 = Math.min(20.0, tps[0]);
        s.tpsAvg = Math.min(20.0, (tps[0] + tps[1] + tps[2]) / 3.0);
        add(p.getUniqueId(), s);
    }

    // ------------------------------------------------------------ storage

    private void add(UUID u, Snapshot s) {
        List<Snapshot> list = cache.computeIfAbsent(u, this::load);
        int max = plugin.getConfig().getInt("snapshots.max-per-type." + s.type.toLowerCase(Locale.ROOT), 20);
        String yaml;
        synchronized (list) {
            list.add(s);
            long count = list.stream().filter(x -> x.type.equals(s.type)).count();
            while (count > max) {
                for (Iterator<Snapshot> it = list.iterator(); it.hasNext(); ) {
                    if (it.next().type.equals(s.type)) {
                        it.remove();
                        break;
                    }
                }
                count--;
            }
            YamlConfiguration c = new YamlConfiguration();
            List<Map<String, Object>> maps = new ArrayList<>();
            for (Snapshot x : list) maps.add(x.toMap());
            c.set("snapshots", maps);
            yaml = c.saveToString();
        }
        final File f = new File(dir, u + ".yml");
        final String out = yaml;
        plugin.data().async(() -> plugin.data().write(f, out));
    }

    private List<Snapshot> load(UUID u) {
        List<Snapshot> list = new ArrayList<>();
        File f = new File(dir, u + ".yml");
        if (f.exists()) {
            YamlConfiguration c = YamlConfiguration.loadConfiguration(f);
            for (Map<?, ?> m : c.getMapList("snapshots")) list.add(Snapshot.fromMap(m));
        }
        return list;
    }

    /** Newest first. */
    public List<Snapshot> list(UUID u, String type) {
        List<Snapshot> src = cache.computeIfAbsent(u, this::load);
        List<Snapshot> out = new ArrayList<>();
        synchronized (src) {
            for (Snapshot s : src) if (type == null || s.type.equals(type)) out.add(s);
        }
        out.sort((a, b) -> Long.compare(b.time, a.time));
        return out;
    }

    public int count(UUID u, String type) {
        return list(u, type).size();
    }

    /** Free memory for players that are no longer online. */
    public void unload(UUID u) {
        cache.remove(u);
    }

    /** Replace the player's whole inventory (armor and offhand included) with a snapshot. Main thread only. */
    public void restore(Player p, Snapshot s) {
        ItemStack[] items = decode(s);
        PlayerInventory inv = p.getInventory();
        inv.clear();
        for (int i = 0; i < 41; i++) {
            if (!Items.isAir(items[i])) inv.setItem(i, items[i]);
        }
        p.updateInventory();
    }

    /** @return 41 slots: 0-8 hotbar, 9-35 storage, 36 boots, 37 leggings, 38 chestplate, 39 helmet, 40 offhand */
    public ItemStack[] decode(Snapshot s) {
        ItemStack[] out = new ItemStack[41];
        try {
            ItemStack[] raw = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(s.inventory));
            for (int i = 0; i < Math.min(41, raw.length); i++) out[i] = raw[i];
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not decode a snapshot: " + ex.getMessage());
        }
        return out;
    }
}
