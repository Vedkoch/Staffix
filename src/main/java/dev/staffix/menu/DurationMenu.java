// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Durations;
import dev.staffix.Items;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.data.Punishment;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Step 2 of ban / mute: choose the duration on the offence ladder. */
public final class DurationMenu extends TargetMenu {
    private final String kind;
    private final String offence;
    private final String display;
    private final List<String> durations;

    public DurationMenu(Staffix plugin, Player viewer, UUID target, String targetName, String kind, String offence) {
        super(plugin, viewer, target, targetName);
        this.kind = kind;
        this.offence = offence;
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection(Perms.section(kind) + "." + offence);
        this.display = sec == null ? offence : sec.getString("display", offence);
        this.durations = sec == null ? List.of() : sec.getStringList("durations");
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        Map<String, String> ph = ph();
        ph.put("offence", display);
        return plugin.menus().title("duration-select." + kind + "-title", ph);
    }

    @Override
    protected void build() {
        fillFrame();
        int n = Math.min(7, durations.size());
        int start = 10 + (7 - n) / 2;
        String type = kind.equals("ban") ? Punishment.BAN : Punishment.MUTE;
        int recommended = Math.min(data().count(type, offence), Math.max(0, n - 1));
        List<String> mats = plugin.menus().list("duration-select.materials");
        String recText = plugin.menus().str("duration-select.recommended", "");

        for (int i = 0; i < n; i++) {
            String key = durations.get(i);
            String label = Durations.label(key);
            Map<String, String> ph = new HashMap<>();
            ph.put("offence", display);
            ph.put("duration", label);

            if (!Perms.hasTier(viewer, kind, offence, key)) {
                set(start + i, Items.make(Material.BARRIER, Text.item("<red>" + label + " <dark_gray>(locked)", null),
                        Text.itemList(plugin.menus().list("common.locked.lore"), ph), false));
                continue;
            }
            Material mat = Durations.isPerm(key)
                    ? Items.material(plugin.menus().str("duration-select.perm-material", "BEDROCK"), Material.BEDROCK)
                    : Items.material(mats.isEmpty() ? null : mats.get(Math.min(i, mats.size() - 1)), Material.PAPER);
            List<String> raw = new ArrayList<>();
            for (String l : plugin.menus().list("duration-select.lore")) {
                raw.add(l.replace("{recommended}", i == recommended ? recText : ""));
            }
            set(start + i, Items.make(mat, Text.item((kind.equals("ban") ? "<red>" : "<gold>") + "<bold>" + label, null),
                    Text.itemList(raw, ph), i == recommended), e -> choose(key, label));
        }
        backButton(() -> go(new OffenceMenu(plugin, viewer, target, targetName, kind)));
        closeButton();
    }

    private void choose(String key, String label) {
        Runnable apply = () -> {
            if (kind.equals("ban")) plugin.punishments().ban(viewer, target, targetName, offence, key);
            else plugin.punishments().mute(viewer, target, targetName, offence, key);
            backToMain();
        };
        if (Durations.isPerm(key) && plugin.getConfig().getBoolean("confirm-permanent", true)) {
            go(new ConfirmMenu(plugin, viewer, target, targetName, kind,
                    List.of("<gray>Offence: <white>" + display, "<gray>Duration: <white>Permanent"),
                    apply, () -> go(this)));
        } else {
            apply.run();
        }
    }
}
