// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Staffix;
import dev.staffix.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Reads menus.yml - the editable "skin" of every menu. */
public final class MenuConfig {
    private final Staffix plugin;
    private YamlConfiguration cfg = new YamlConfiguration();

    public MenuConfig(Staffix plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        File f = new File(plugin.getDataFolder(), "menus.yml");
        if (!f.exists()) plugin.saveResource("menus.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
        try (InputStream in = plugin.getResource("menus.yml")) {
            if (in != null) cfg.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
        } catch (Exception ignored) {
        }
    }

    public String str(String path, String def) {
        return cfg.getString(path, def);
    }

    public List<String> list(String path) {
        return cfg.getStringList(path);
    }

    public int slot(String path, int def) {
        return cfg.getInt(path + ".slot", def);
    }

    public Component title(String path, Map<String, String> ph) {
        return Text.parse(cfg.getString(path, "<white>Menu"), ph);
    }

    public ItemStack filler() {
        return item("filler", null, null);
    }

    public ItemStack item(String path, Map<String, String> ph) {
        return item(path, ph, null);
    }

    /** Build an item from a menus.yml section (material, name, lore, glow). */
    public ItemStack item(String path, Map<String, String> ph, OfflinePlayer head) {
        Material m = Items.material(cfg.getString(path + ".material"), Material.STONE);
        ItemStack it = Items.make(m, Text.item(cfg.getString(path + ".name", " "), ph),
                Text.itemList(cfg.getStringList(path + ".lore"), ph), cfg.getBoolean(path + ".glow", false));
        if (head != null) {
            ItemMeta meta = it.getItemMeta();
            if (meta instanceof SkullMeta sm) {
                sm.setOwningPlayer(head);
                it.setItemMeta(sm);
            }
        }
        return it;
    }

    /** Same item, but replaced by a red "no permission" barrier. */
    public ItemStack locked(String path, Map<String, String> ph) {
        Material m = Items.material(cfg.getString("common.locked.material"), Material.BARRIER);
        Component name = Text.item("<red>" + Text.plain(Text.item(cfg.getString(path + ".name", " "), ph))
                .replace("<", "") + " <dark_gray>(locked)", null);
        return Items.make(m, name, Text.itemList(cfg.getStringList("common.locked.lore"), ph), false);
    }
}
