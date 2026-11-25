// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.data;

import dev.staffix.Staffix;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Player files (data/players/<uuid>.yml), name + IP index (data/index.yml) and one async writer thread. */
public final class DataManager {
    private final Staffix plugin;
    private final File playersDir;
    private final File indexFile;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();
    private final Map<String, UUID> names = new ConcurrentHashMap<>();          // lowercase name -> uuid
    private final Map<String, Set<UUID>> ipIndex = new ConcurrentHashMap<>();   // ip -> accounts
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> new Thread(r, "Staffix-IO"));
    private volatile boolean indexDirty;

    public DataManager(Staffix plugin) {
        this.plugin = plugin;
        File dir = new File(plugin.getDataFolder(), "data");
        this.playersDir = new File(dir, "players");
        this.indexFile = new File(dir, "index.yml");
        playersDir.mkdirs();
        loadIndex();
    }

    // ------------------------------------------------------------ player data

    public PlayerData get(UUID uuid, String nameHint) {
        return cache.computeIfAbsent(uuid, u -> {
            PlayerData d = new PlayerData(u);
            File f = file(u);
            if (f.exists()) d.load(YamlConfiguration.loadConfiguration(f));
            if (d.name == null && nameHint != null) d.name = nameHint;
            return d;
        });
    }

    public PlayerData get(UUID uuid) {
        return get(uuid, null);
    }

    public void save(PlayerData d) {
        final String yaml = d.toYaml();
        final File f = file(d.uuid);
        io.execute(() -> write(f, yaml));
    }

    private File file(UUID u) {
        return new File(playersDir, u + ".yml");
    }

    public void write(File f, String content) {
        try {
            f.getParentFile().mkdirs();
            Files.writeString(f.toPath(), content, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not write " + f.getName() + ": " + ex.getMessage());
        }
    }

    public void async(Runnable r) {
        io.execute(r);
    }

    // ------------------------------------------------------------ names / ips

    public void recordJoin(Player p) {
        PlayerData d = get(p.getUniqueId(), p.getName());
        d.name = p.getName();
        long now = System.currentTimeMillis();
        if (d.firstJoin == 0) d.firstJoin = now;
        d.lastSeen = now;
        if (p.getAddress() != null && p.getAddress().getAddress() != null) {
            String ip = p.getAddress().getAddress().getHostAddress();
            if (!d.ips.contains(ip)) d.ips.add(ip);
            ipIndex.computeIfAbsent(ip, k -> ConcurrentHashMap.newKeySet()).add(p.getUniqueId());
        }
        names.put(p.getName().toLowerCase(Locale.ROOT), p.getUniqueId());
        indexDirty = true;
    }

    /** Find a UUID by (case-insensitive) name: online, our own index, then the server's cache. */
    public UUID resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online.getUniqueId();
        UUID u = names.get(name.toLowerCase(Locale.ROOT));
        if (u != null) return u;
        OfflinePlayer off = Bukkit.getOfflinePlayerIfCached(name);
        return off == null ? null : off.getUniqueId();
    }

    public String nameOf(UUID u) {
        PlayerData d = get(u);
        if (d.name != null) return d.name;
        OfflinePlayer off = Bukkit.getOfflinePlayer(u);
        return off.getName() == null ? u.toString().substring(0, 8) : off.getName();
    }

    public Collection<String> knownNames() {
        List<String> out = new ArrayList<>();
        for (UUID u : names.values()) {
            PlayerData d = cache.get(u);
            if (d != null && d.name != null) out.add(d.name);
        }
        return out;
    }

    /** Other accounts that share at least one IP with this account -> the IPs they share. */
    public Map<UUID, Set<String>> linked(UUID uuid) {
        Map<UUID, Set<String>> out = new LinkedHashMap<>();
        for (String ip : new ArrayList<>(get(uuid).ips)) {
            Set<UUID> users = ipIndex.get(ip);
            if (users == null) continue;
            for (UUID other : users) {
                if (!other.equals(uuid)) out.computeIfAbsent(other, k -> new LinkedHashSet<>()).add(ip);
            }
        }
        return out;
    }

    // ------------------------------------------------------------ index file

    private static String key(String ip) {
        return ip.replace('.', '_').replace(':', '-');
    }

    private static String unkey(String k) {
        return k.contains("-") ? k.replace('-', ':') : k.replace('_', '.');
    }

    private void loadIndex() {
        if (!indexFile.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(indexFile);
        ConfigurationSection n = c.getConfigurationSection("names");
        if (n != null) {
            for (String k : n.getKeys(false)) {
                try {
                    names.put(k, UUID.fromString(Objects.requireNonNull(n.getString(k))));
                } catch (Exception ignored) {
                }
            }
        }
        ConfigurationSection i = c.getConfigurationSection("ips");
        if (i != null) {
            for (String k : i.getKeys(false)) {
                Set<UUID> set = ConcurrentHashMap.newKeySet();
                for (String s : i.getStringList(k)) {
                    try {
                        set.add(UUID.fromString(s));
                    } catch (Exception ignored) {
                    }
                }
                ipIndex.put(unkey(k), set);
            }
        }
    }

    public void flushIndex() {
        if (!indexDirty) return;
        indexDirty = false;
        YamlConfiguration c = new YamlConfiguration();
        for (Map.Entry<String, UUID> e : names.entrySet()) c.set("names." + e.getKey(), e.getValue().toString());
        for (Map.Entry<String, Set<UUID>> e : ipIndex.entrySet()) {
            List<String> l = new ArrayList<>();
            for (UUID u : e.getValue()) l.add(u.toString());
            c.set("ips." + key(e.getKey()), l);
        }
        final String yaml = c.saveToString();
        io.execute(() -> write(indexFile, yaml));
    }

    public void shutdown() {
        indexDirty = true;
        flushIndex();
        for (PlayerData d : cache.values()) save(d);
        io.shutdown();
        try {
            io.awaitTermination(15, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
