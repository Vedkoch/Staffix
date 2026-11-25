// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.manager.PunishmentService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pick a reason for a warning or a kick: ready-made reasons from config.yml, or type your own in chat. */
public final class ReasonMenu extends TargetMenu {
    private final boolean warn;

    /** @param kind "warn" or "kick" */
    public ReasonMenu(Staffix plugin, Player viewer, UUID target, String targetName, String kind) {
        super(plugin, viewer, target, targetName);
        this.warn = kind.equals("warn");
    }

    @Override
    protected int size() {
        return 36;
    }

    private Map<String, String> phWith(String reason) {
        Map<String, String> ph = ph();
        ph.put("action", warn ? "Warn" : "Kick");
        ph.put("reason", reason == null ? "" : reason);
        return ph;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("reason.title", phWith(null));
    }

    @Override
    protected void build() {
        fillFrame();
        var m = plugin.menus();
        List<String> reasons = plugin.getConfig().getStringList(warn ? "warn.reasons" : "kick.reasons");
        for (int i = 0; i < Math.min(7, reasons.size()); i++) {
            String reason = reasons.get(i);
            set(10 + i, m.item("reason.entry", phWith(reason)), e -> run(reason));
        }
        set(m.slot("reason.custom", 22), m.item("reason.custom", phWith(null)), e -> {
            if (!allowed()) return;
            plugin.prompts().ask(viewer, warn ? "prompt-reason-warn" : "prompt-reason-kick", ph(),
                    text -> {
                        run(text);
                    }, () -> new ReasonMenu(plugin, viewer, target, targetName, warn ? "warn" : "kick").open());
        });
        backButton(this::backToMain);
        closeButton();
    }

    private boolean allowed() {
        if (viewer.hasPermission(warn ? Perms.WARN : Perms.KICK)) return true;
        viewer.closeInventory();
        plugin.send(viewer, "no-permission");
        return false;
    }

    private void run(String raw) {
        if (!allowed()) return;
        String reason = PunishmentService.cleanReason(raw);
        if (reason.isEmpty()) return;
        if (warn) plugin.punishments().warn(viewer, target, targetName, reason);
        else plugin.punishments().kick(viewer, target, targetName, reason);
        if (viewer.isOnline()) backToMain();
    }
}
