// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Items;
import dev.staffix.Perms;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.manager.Leaderboard;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** /stafftop - the weekly staff leaderboard (3 points per punishment). Toggle between this week and last week. */
public final class LeaderboardMenu extends Menu {
    private final Runnable back;
    private boolean lastWeek;
    private int page = 0;

    /** @param back where the back button goes, or null for no back button */
    public LeaderboardMenu(Staffix plugin, Player viewer, Runnable back) {
        super(plugin, viewer);
        this.back = back;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return plugin.menus().title(lastWeek ? "leaderboard.title-last" : "leaderboard.title", null);
    }

    private Map<String, String> ph(int rank, Leaderboard.Stat s) {
        Map<String, String> ph = new HashMap<>();
        ph.put("rank", String.valueOf(rank));
        ph.put("player", s.name);
        ph.put("points", String.valueOf(s.points));
        ph.put("punishments", String.valueOf(s.punishments()));
        ph.put("bans", String.valueOf(s.count("BAN")));
        ph.put("mutes", String.valueOf(s.count("MUTE")));
        ph.put("warns", String.valueOf(s.count("WARN")));
        ph.put("kicks", String.valueOf(s.count("KICK")));
        ph.put("alltime", String.valueOf(plugin.leaderboard().allTimePunishments(s.id)));
        return ph;
    }

    @Override
    protected void build() {
        var m = plugin.menus();
        Leaderboard lb = plugin.leaderboard();
        List<Leaderboard.Stat> list = lastWeek ? lb.lastWeek()
                : lb.standings(plugin.getConfig().getBoolean("leaderboard.show-role-members", true));
        int pages = Math.max(1, (int) Math.ceil(list.size() / 45.0));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            Leaderboard.Stat s = list.get(idx);
            int rank = idx + 1;
            String path = rank == 1 ? "leaderboard.first" : rank == 2 ? "leaderboard.second" : rank == 3 ? "leaderboard.third" : "leaderboard.entry";
            set(i, m.item(path, ph(rank, s), Bukkit.getOfflinePlayer(s.id)));
        }
        if (list.isEmpty()) set(m.slot("leaderboard.empty", 22), m.item("leaderboard.empty", null));
        fillRow(5);

        Map<String, String> info = new HashMap<>();
        info.put("time", lb.timeLeft());
        info.put("points", String.valueOf(lb.pointsPerPunishment()));
        info.put("ended", lastWeek && lb.lastWeekEnded() > 0 ? plugin.date(lb.lastWeekEnded()) : "-");
        set(m.slot("leaderboard.info", 47), m.item(lastWeek ? "leaderboard.info-last" : "leaderboard.info", info));

        set(m.slot("leaderboard.toggle", 51), m.item(lastWeek ? "leaderboard.show-current" : "leaderboard.show-last", info), e -> {
            lastWeek = !lastWeek;
            page = 0;
            refresh();
        });
        if (viewer.hasPermission(Perms.ADMIN) || viewer.isOp()) {
            set(m.slot("leaderboard.feed", 53), m.item("leaderboard.feed", null), e -> {
                List<LogMenu.Line> lines = LogLines.staff(plugin, plugin.staffLog().recentAll(90));
                go(new LogMenu(plugin, viewer, "logs.feed.title", Map.of(), lines,
                        () -> new LeaderboardMenu(plugin, viewer, back).open()));
            });
        }
        if (back != null) backButton(back);
        closeButton();
        if (page > 0) {
            set(m.slot("common.prev", 48), m.item("common.prev", null), e -> {
                page--;
                refresh();
            });
        }
        if (page < pages - 1) {
            set(m.slot("common.next", 50), m.item("common.next", null), e -> {
                page++;
                refresh();
            });
        }
    }
}
