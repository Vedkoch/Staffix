// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.manager;

import dev.staffix.Staffix;
import dev.staffix.data.Report;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;

/**
 * Player reports, stored in data/reports.yml. Open reports stay until staff review them; a reviewed report
 * (resolved or denied) stays visible in /reports for reports.keep-minutes (default 60) and then only shows up in
 * the player's report history (their /punish panel). Nothing is deleted. Main thread only.
 */
public final class ReportManager {
    private final Staffix plugin;
    private final File file;
    private final List<Report> reports = new ArrayList<>();
    private final Map<UUID, Long> lastReport = new HashMap<>();

    public ReportManager(Staffix plugin) {
        this.plugin = plugin;
        this.file = new File(new File(plugin.getDataFolder(), "data"), "reports.yml");
        load();
    }

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> m : c.getMapList("reports")) {
            Report r = Report.fromMap(m);
            if (r != null) reports.add(r);
        }
    }

    /** Written on the shared IO thread so the server never waits on disk. */
    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Report r : reports) list.add(r.toMap());
        c.set("reports", list);
        final String yaml = c.saveToString();
        plugin.data().async(() -> plugin.data().write(file, yaml));
    }

    // ------------------------------------------------------------ settings

    private long keepMillis() {
        return Math.max(1, plugin.getConfig().getLong("reports.keep-minutes", 60)) * 60_000L;
    }

    public int maxReasonLength() {
        return Math.max(5, plugin.getConfig().getInt("reports.max-reason-length", 100));
    }

    /** Milliseconds from now until this reviewed report disappears from /reports. */
    public long expiresIn(Report r) {
        return r.reviewedAt + keepMillis() - System.currentTimeMillis();
    }

    // ------------------------------------------------------------ creating

    /** Seconds the reporter still has to wait, 0 if they may report now. */
    public int cooldownLeft(UUID reporter) {
        long wait = Math.max(0, plugin.getConfig().getLong("reports.cooldown-seconds", 60)) * 1000L;
        Long last = lastReport.get(reporter);
        if (last == null || wait == 0) return 0;
        long left = last + wait - System.currentTimeMillis();
        return left <= 0 ? 0 : (int) Math.ceil(left / 1000.0);
    }

    public boolean alreadyReported(UUID reporter, UUID target) {
        for (Report r : reports) if (r.isOpen() && r.reporter.equals(reporter) && r.target.equals(target)) return true;
        return false;
    }

    public Report create(UUID reporter, String reporterName, UUID target, String targetName, String reason) {
        Report r = new Report(UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT),
                reporter, reporterName, target, targetName, reason, System.currentTimeMillis());
        reports.add(r);
        lastReport.put(reporter, r.time);
        if (lastReport.size() > 200) lastReport.values().removeIf(t -> r.time - t > 3_600_000L);
        save();
        return r;
    }

    // ------------------------------------------------------------ reading

    /** Number of OPEN reports against a player (shown in their control panel). */
    public int openAgainst(UUID target) {
        int n = 0;
        for (Report r : reports) if (r.isOpen() && r.target.equals(target)) n++;
        return n;
    }

    /** What /reports shows: open reports first (newest first), then recently reviewed ones. */
    public List<Report> visible() {
        long keep = keepMillis(), now = System.currentTimeMillis();
        List<Report> open = new ArrayList<>();
        List<Report> done = new ArrayList<>();
        for (Report r : reports) {
            if (r.isOpen()) open.add(r);
            else if (now - r.reviewedAt < keep) done.add(r);
        }
        open.sort(Comparator.comparingLong((Report r) -> r.time).reversed());
        done.sort(Comparator.comparingLong((Report r) -> r.reviewedAt).reversed());
        open.addAll(done);
        return open;
    }

    public int openCount() {
        int n = 0;
        for (Report r : reports) if (r.isOpen()) n++;
        return n;
    }

    // ------------------------------------------------------------ reviewing

    /** @return false if somebody else already reviewed it (or it has been deleted). */
    public boolean review(Report r, String status, String staffName) {
        if (!reports.contains(r) || !r.isOpen()) return false;
        r.status = status;
        r.reviewer = staffName;
        r.reviewedAt = System.currentTimeMillis();
        save();
        return true;
    }

    /** Every report ever made on a player (open and reviewed), newest first. */
    public List<Report> history(UUID target) {
        List<Report> out = new ArrayList<>();
        for (Report r : reports) if (r.target.equals(target)) out.add(r);
        out.sort(Comparator.comparingLong((Report r) -> r.time).reversed());
        return out;
    }
}
