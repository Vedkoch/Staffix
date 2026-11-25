// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Durations;
import dev.staffix.Staffix;
import dev.staffix.Util;
import dev.staffix.data.Role;
import dev.staffix.discord.Embed;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Weekly staff leaderboard. Every punishment (ban, mute, warn, kick) is worth 3 points. Points and the board reset
 * once a week (day / hour / time zone in config.yml); the finished week is posted to Discord as the winners.
 * Stored in data/leaderboard.yml. Main thread only.
 */
public final class Leaderboard {
    public static final class Stat {
        public final UUID id;
        public String name;
        public int points;
        public final Map<String, Integer> counts = new LinkedHashMap<>();

        public Stat(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        public int punishments() {
            int n = 0;
            for (int v : counts.values()) n += v;
            return n;
        }

        public int count(String action) {
            return counts.getOrDefault(action, 0);
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id.toString());
            m.put("name", name);
            m.put("points", points);
            m.put("counts", new LinkedHashMap<>(counts));
            return m;
        }

        static Stat fromMap(Map<?, ?> m) {
            try {
                Stat s = new Stat(UUID.fromString(Util.str(m, "id", "")), Util.str(m, "name", "?"));
                s.points = Util.intv(m, "points", 0);
                if (m.get("counts") instanceof Map<?, ?> cm) {
                    for (Map.Entry<?, ?> en : cm.entrySet()) {
                        try {
                            s.counts.put(String.valueOf(en.getKey()), Integer.parseInt(String.valueOf(en.getValue())));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                return s;
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }

        Stat copy() {
            Stat c = new Stat(id, name);
            c.points = points;
            c.counts.putAll(counts);
            return c;
        }
    }

    private final Staffix plugin;
    private final File file;
    private final Map<UUID, Stat> week = new LinkedHashMap<>();
    private final Map<UUID, Integer> allTime = new LinkedHashMap<>();
    private List<Stat> lastWeek = new ArrayList<>();
    private long lastWeekEnded;
    private long weekEnd;
    private volatile String messageId = "";
    private boolean dirty;
    private boolean boardDirty = true;
    private long lastPush;

    public Leaderboard(Staffix plugin) {
        this.plugin = plugin;
        this.file = new File(new File(plugin.getDataFolder(), "data"), "leaderboard.yml");
        load();
        if (weekEnd <= 0) {
            weekEnd = nextReset(System.currentTimeMillis());
            dirty = true;
        }
    }

    // ------------------------------------------------------------ storage

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        weekEnd = c.getLong("week-end", 0);
        messageId = c.getString("message-id", "");
        for (Map<?, ?> m : c.getMapList("week")) {
            Stat s = Stat.fromMap(m);
            if (s != null) week.put(s.id, s);
        }
        ConfigurationSection at = c.getConfigurationSection("all-time");
        if (at != null) {
            for (String k : at.getKeys(false)) {
                try {
                    allTime.put(UUID.fromString(k), at.getInt(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        lastWeekEnded = c.getLong("last-week.ended", 0);
        for (Map<?, ?> m : c.getMapList("last-week.top")) {
            Stat s = Stat.fromMap(m);
            if (s != null) lastWeek.add(s);
        }
    }

    private String yaml() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("week-end", weekEnd);
        c.set("message-id", messageId);
        List<Map<String, Object>> w = new ArrayList<>();
        for (Stat s : week.values()) w.add(s.toMap());
        c.set("week", w);
        for (Map.Entry<UUID, Integer> en : allTime.entrySet()) c.set("all-time." + en.getKey(), en.getValue());
        c.set("last-week.ended", lastWeekEnded);
        List<Map<String, Object>> l = new ArrayList<>();
        for (Stat s : lastWeek) l.add(s.toMap());
        c.set("last-week.top", l);
        return c.saveToString();
    }

    public void save() {
        if (!dirty) return;
        dirty = false;
        final String y = yaml();
        plugin.data().async(() -> plugin.data().write(file, y));
    }

    public void saveNow() {
        dirty = false;
        plugin.data().write(file, yaml());
    }

    public String messageId() {
        return messageId;
    }

    /** Called from the Discord thread once the board message exists. */
    public void setMessageId(String id) {
        this.messageId = id;
        this.dirty = true;
    }

    // ------------------------------------------------------------ points

    private boolean isPunishment(String action) {
        return plugin.getConfig().getStringList("leaderboard.punishment-actions").contains(action);
    }

    public int pointsPerPunishment() {
        return Math.max(0, plugin.getConfig().getInt("leaderboard.points-per-punishment", 3));
    }

    /** Called for every staff log entry. @return the points it was worth (0 if none) */
    public int record(StaffLog.Entry e) {
        if (e.staff() == null || e.staff().equals(new UUID(0L, 0L))) return 0; // console / automatic actions
        if (!isPunishment(e.action())) return 0;
        int pts = pointsPerPunishment();
        Stat s = week.computeIfAbsent(e.staff(), id -> new Stat(id, e.staffName()));
        s.name = e.staffName();
        s.points += pts;
        s.counts.merge(e.action(), 1, Integer::sum);
        allTime.merge(e.staff(), 1, Integer::sum);
        dirty = true;
        boardDirty = true;
        return pts;
    }

    public Stat statOf(UUID u) {
        return week.get(u);
    }

    public int allTimePunishments(UUID u) {
        return allTime.getOrDefault(u, 0);
    }

    /** This week, best first. With zeroes = role members who have not punished anyone yet are listed at the bottom. */
    public List<Stat> standings(boolean withZeroes) {
        List<Stat> out = new ArrayList<>();
        for (Stat s : week.values()) if (s.points > 0) out.add(s);
        if (withZeroes) {
            for (Role r : plugin.roles().sorted()) {
                for (UUID u : r.members) {
                    if (week.containsKey(u) && week.get(u).points > 0) continue;
                    if (out.stream().anyMatch(x -> x.id.equals(u))) continue;
                    out.add(new Stat(u, plugin.data().nameOf(u)));
                }
            }
        }
        out.sort(Comparator.<Stat>comparingInt(s -> -s.points)
                .thenComparingInt(s -> -s.punishments())
                .thenComparing(s -> s.name.toLowerCase(Locale.ROOT)));
        return out;
    }

    public List<Stat> lastWeek() {
        return lastWeek;
    }

    public long lastWeekEnded() {
        return lastWeekEnded;
    }

    public String timeLeft() {
        return Durations.span(Math.max(0, weekEnd - System.currentTimeMillis()));
    }

    public long weekEnd() {
        return weekEnd;
    }

    // ------------------------------------------------------------ weekly reset

    private ZoneId zone() {
        try {
            return ZoneId.of(plugin.getConfig().getString("leaderboard.reset.timezone", "UTC"));
        } catch (Exception ex) {
            return ZoneOffset.UTC;
        }
    }

    /** The next time (after "now") that the configured weekday and hour happen. */
    public long nextReset(long now) {
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(plugin.getConfig().getString("leaderboard.reset.day", "MONDAY").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            day = DayOfWeek.MONDAY;
        }
        int hour = Math.max(0, Math.min(23, plugin.getConfig().getInt("leaderboard.reset.hour", 0)));
        ZonedDateTime n = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone());
        ZonedDateTime t = n.with(TemporalAdjusters.nextOrSame(day)).withHour(hour).withMinute(0).withSecond(0).withNano(0);
        if (!t.isAfter(n)) t = t.plusWeeks(1);
        return t.toInstant().toEpochMilli();
    }

    /** Runs every minute: weekly reset, throttled Discord updates, saving. */
    public void tick() {
        long now = System.currentTimeMillis();
        if (now >= weekEnd) rollover(now);
        long every = Math.max(1, plugin.getConfig().getLong("discord.update-minutes", 5)) * 60_000L;
        if (boardDirty && now - lastPush >= every) pushNow();
        save();
    }

    private void rollover(long now) {
        List<Stat> top = standings(false);
        lastWeek = new ArrayList<>();
        for (Stat s : top) lastWeek.add(s.copy());
        lastWeekEnded = weekEnd;
        if (!top.isEmpty()) plugin.discord().winners(winnersEmbed(top, lastWeekEnded));
        week.clear();
        weekEnd = nextReset(now);
        dirty = true;
        plugin.getLogger().info("Staff leaderboard reset. Next reset in " + timeLeft() + ".");
        pushNow();
        save();
    }

    // ------------------------------------------------------------ discord

    public void pushNow() {
        lastPush = System.currentTimeMillis();
        boardDirty = false;
        plugin.discord().updateBoard(boardEmbed());
    }

    private static String medal(int rank) {
        return switch (rank) {
            case 1 -> "\uD83E\uDD47";
            case 2 -> "\uD83E\uDD48";
            case 3 -> "\uD83E\uDD49";
            default -> "`#" + rank + "`";
        };
    }

    private String lines(List<Stat> list, int max) {
        StringBuilder sb = new StringBuilder();
        int rank = 1;
        for (Stat s : list) {
            if (rank > max) break;
            sb.append(medal(rank)).append(" **").append(Embed.md(s.name)).append("** \u2014 **").append(s.points)
                    .append(" pts** \u00B7 ").append(s.punishments()).append(s.punishments() == 1 ? " punishment" : " punishments").append('\n');
            rank++;
        }
        return sb.toString();
    }

    public Embed boardEmbed() {
        int per = pointsPerPunishment();
        long end = weekEnd / 1000;
        List<Stat> top = standings(false);
        StringBuilder d = new StringBuilder();
        d.append("Resets <t:").append(end).append(":R> (<t:").append(end).append(":F>)\n");
        d.append(per).append(" points for every ban, mute, warn or kick.\n\n");
        d.append(top.isEmpty() ? "*Nobody has any points yet this week.*" : lines(top, Math.max(1, plugin.getConfig().getInt("leaderboard.discord-top", 15))));
        Embed e = new Embed().title("\uD83C\uDFC6 Staff Leaderboard \u2014 this week").description(d.toString())
                .color(0xF1C40F).timestamp(System.currentTimeMillis()).footer("Staffix \u2022 updated");
        if (!lastWeek.isEmpty()) {
            Stat w = lastWeek.get(0);
            e.field("Last week's winner", "\uD83D\uDC51 **" + Embed.md(w.name) + "** \u2014 " + w.points + " pts", false);
        }
        return e;
    }

    private Embed winnersEmbed(List<Stat> top, long ended) {
        StringBuilder d = new StringBuilder("Week ended <t:" + (ended / 1000) + ":F>\n\n");
        d.append(lines(top, 10));
        return new Embed().title("\uD83C\uDFC6 Weekly Staff Winners").description(d.toString())
                .color(0xE67E22).timestamp(System.currentTimeMillis())
                .footer("Staffix \u2022 points have been reset for the new week");
    }
}
