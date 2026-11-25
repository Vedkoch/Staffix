// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.data;

import dev.staffix.Util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** A player report. Stays OPEN until staff mark it RESOLVED or DENIED; reviewed reports are dropped after a while. */
public final class Report {
    public static final String OPEN = "OPEN", RESOLVED = "RESOLVED", DENIED = "DENIED";

    public final String id;
    public final UUID reporter;
    public final String reporterName;
    public final UUID target;
    public final String targetName;
    public final String reason;
    public final long time;

    public volatile String status = OPEN;
    public volatile String reviewer = "-";
    public volatile long reviewedAt;

    public Report(String id, UUID reporter, String reporterName, UUID target, String targetName, String reason, long time) {
        this.id = id;
        this.reporter = reporter;
        this.reporterName = reporterName;
        this.target = target;
        this.targetName = targetName;
        this.reason = reason;
        this.time = time;
    }

    public boolean isOpen() {
        return OPEN.equals(status);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("reporter", reporter.toString());
        m.put("reporter-name", reporterName);
        m.put("target", target.toString());
        m.put("target-name", targetName);
        m.put("reason", reason);
        m.put("time", time);
        m.put("status", status);
        m.put("reviewer", reviewer);
        m.put("reviewed-at", reviewedAt);
        return m;
    }

    /** @return null if the entry is damaged (bad UUIDs) */
    public static Report fromMap(Map<?, ?> m) {
        try {
            Report r = new Report(Util.str(m, "id", "?"),
                    UUID.fromString(Util.str(m, "reporter", "")), Util.str(m, "reporter-name", "?"),
                    UUID.fromString(Util.str(m, "target", "")), Util.str(m, "target-name", "?"),
                    Util.str(m, "reason", "-"), Util.lng(m, "time", 0));
            r.status = Util.str(m, "status", OPEN);
            r.reviewer = Util.str(m, "reviewer", "-");
            r.reviewedAt = Util.lng(m, "reviewed-at", 0);
            return r;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
