// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

import dev.staffix.Staffix;
import dev.staffix.data.Report;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;

/** One report: green concrete = resolved, red concrete = denied. Either one files it away for an hour. */
public final class ReportReviewMenu extends Menu {
    private final Report report;

    public ReportReviewMenu(Staffix plugin, Player viewer, Report report) {
        super(plugin, viewer);
        this.report = report;
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        return plugin.menus().title("report-review.title", ReportsMenu.placeholders(plugin, report));
    }

    @Override
    protected void build() {
        fillFrame();
        var m = plugin.menus();
        Map<String, String> ph = ReportsMenu.placeholders(plugin, report);
        set(m.slot("report-review.info", 13), m.item("report-review.info", ph, Bukkit.getOfflinePlayer(report.target)));
        set(m.slot("report-review.resolve", 11), m.item("report-review.resolve", ph), e -> review(Report.RESOLVED));
        set(m.slot("report-review.deny", 15), m.item("report-review.deny", ph), e -> review(Report.DENIED));
        backButton(() -> go(new ReportsMenu(plugin, viewer)));
    }

    private void review(String status) {
        Map<String, String> ph = ReportsMenu.placeholders(plugin, report);
        if (!viewer.hasPermission(dev.staffix.Perms.REPORTS)) {
            plugin.send(viewer, "no-permission");
            viewer.closeInventory();
            return;
        }
        if (!plugin.reports().review(report, status, viewer.getName())) {
            plugin.send(viewer, "report-already-reviewed", ph);
            go(new ReportsMenu(plugin, viewer));
            return;
        }
        ph = ReportsMenu.placeholders(plugin, report);
        boolean resolved = status.equals(Report.RESOLVED);
        plugin.send(viewer, "report-reviewed", ph);
        Player reporter = Bukkit.getPlayer(report.reporter);
        if (reporter != null) plugin.send(reporter, resolved ? "report-resolved-reporter" : "report-denied-reporter", ph);
        plugin.staffLog().log(viewer, "REPORT_" + status, report.target, report.targetName,
                "by " + report.reporterName + ": " + report.reason);
        plugin.getLogger().info(viewer.getName() + " marked report " + report.id + " (" + report.reporterName + " -> "
                + report.targetName + ") as " + status.toLowerCase());
        go(new ReportsMenu(plugin, viewer));
    }
}
