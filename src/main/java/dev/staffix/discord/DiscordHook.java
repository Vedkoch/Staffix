// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.discord;

import dev.staffix.Durations;
import dev.staffix.Staffix;
import dev.staffix.Text;
import dev.staffix.manager.StaffLog;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sends embeds to Discord through channel webhooks (no bot, no extra libraries). One background thread sends
 * everything in order and waits when Discord says "slow down", so the server never lags because of Discord.
 */
public final class DiscordHook {
    public record Result(boolean ok, int code, String body) {}

    private static final Pattern HOOK = Pattern.compile("https://(?:(?:ptb|canary)\\.)?discord(?:app)?\\.com/api/webhooks/\\d+/[\\w-]+");
    private static final Pattern MESSAGE_ID = Pattern.compile("(?<!\\\\)\"id\"\\s*:\\s*\"(\\d{5,})\"");
    private static final Pattern RETRY = Pattern.compile("\"retry_after\"\\s*:\\s*([0-9.]+)");

    private final Staffix plugin;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Staffix-Discord");
        t.setDaemon(true);
        return t;
    });
    private final Map<UUID, Long> sessions = new ConcurrentHashMap<>();
    private volatile long lastWarn;

    public DiscordHook(Staffix plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ config

    public boolean enabled() {
        return plugin.getConfig().getBoolean("discord.enabled", false);
    }

    /** The webhook URL from config.yml, or "" if it is empty or not a Discord webhook link. */
    private String url(String key) {
        String u = plugin.getConfig().getString(key, "");
        if (u == null) return "";
        u = u.trim();
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        return HOOK.matcher(u).matches() ? u : "";
    }

    public String activityUrl() {
        return url("discord.activity-webhook");
    }

    public String boardUrl() {
        return url("discord.leaderboard-webhook");
    }

    // ------------------------------------------------------------ sending

    private String payload(Embed e, boolean edit) {
        StringBuilder sb = new StringBuilder("{");
        if (!edit) {
            sb.append("\"username\":").append(Embed.q(plugin.getConfig().getString("discord.username", "Staffix"))).append(',');
            String av = plugin.getConfig().getString("discord.avatar-url", "");
            if (av != null && av.startsWith("http")) sb.append("\"avatar_url\":").append(Embed.q(av)).append(',');
        }
        sb.append("\"allowed_mentions\":{\"parse\":[]},\"embeds\":[").append(e.toJson()).append("]}");
        return sb.toString();
    }

    private CompletableFuture<Result> submit(String method, String url, String json) {
        CompletableFuture<Result> f = new CompletableFuture<>();
        try {
            worker.execute(() -> f.complete(sendNow(method, url, json)));
        } catch (RuntimeException ex) { // worker already shut down
            f.complete(new Result(false, -1, "shut down"));
        }
        return f;
    }

    private Result sendNow(String method, String url, String json) {
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "Staffix")
                        .method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int code = r.statusCode();
                if (code == 429) {
                    Thread.sleep(retryAfterMillis(r));
                    continue;
                }
                Thread.sleep(300); // stay well under Discord's rate limit
                return new Result(code >= 200 && code < 300, code, r.body());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return new Result(false, -1, "interrupted");
            } catch (Exception ex) {
                return new Result(false, -1, ex.getMessage() == null ? ex.toString() : ex.getMessage());
            }
        }
        return new Result(false, 429, "rate limited");
    }

    private static long retryAfterMillis(HttpResponse<String> r) {
        double secs = 2.0;
        try {
            String h = r.headers().firstValue("retry-after").orElse(null);
            if (h != null) secs = Double.parseDouble(h);
            else {
                Matcher m = RETRY.matcher(r.body());
                if (m.find()) secs = Double.parseDouble(m.group(1));
            }
        } catch (NumberFormatException ignored) {
        }
        return (long) (Math.min(30.0, Math.max(0.5, secs)) * 1000) + 100;
    }

    private void warn(String what, Result r) {
        long now = System.currentTimeMillis();
        if (now - lastWarn < 60_000L) return;
        lastWarn = now;
        plugin.getLogger().warning("Discord: " + what + " failed (HTTP " + r.code() + "): " + Embed.clip(String.valueOf(r.body()), 200)
                + "  - check the webhook URL in config.yml and /staffix discord test");
    }

    // ------------------------------------------------------------ staff activity channel

    private static String emoji(String action) {
        return switch (action) {
            case "BAN" -> "\uD83D\uDD28";
            case "MUTE" -> "\uD83D\uDD07";
            case "WARN" -> "\u26A0\uFE0F";
            case "KICK" -> "\uD83D\uDC62";
            case "UNBAN", "UNMUTE" -> "\u2705";
            case "FREEZE" -> "\uD83E\uDDCA";
            case "UNFREEZE" -> "\uD83D\uDD25";
            case "STAFFMODE_ON", "STAFFMODE_OFF" -> "\uD83D\uDD75\uFE0F";
            case "SPECTATE_ON", "SPECTATE_OFF" -> "\uD83D\uDC41\uFE0F";
            case "REPORT_RESOLVED" -> "\uD83D\uDCCB";
            case "REPORT_DENIED" -> "\u274C";
            case "AUTO_BAN" -> "\uD83E\uDD16";
            case "STAFF_JOIN" -> "\uD83D\uDFE2";
            case "STAFF_QUIT" -> "\uD83D\uDD34";
            default -> action.startsWith("ROLE") || action.equals("PROMOTE") || action.equals("DEMOTE") ? "\uD83C\uDF96\uFE0F" : "\uD83D\uDCDD";
        };
    }

    private static int color(String action) {
        return switch (action) {
            case "BAN", "AUTO_BAN" -> 0xE74C3C;
            case "MUTE" -> 0xE67E22;
            case "WARN" -> 0xF1C40F;
            case "KICK" -> 0xD35400;
            case "UNBAN", "UNMUTE", "REPORT_RESOLVED" -> 0x2ECC71;
            case "FREEZE" -> 0x3498DB;
            case "UNFREEZE" -> 0x85C1E9;
            case "STAFFMODE_ON", "STAFFMODE_OFF", "SPECTATE_ON", "SPECTATE_OFF" -> 0x9B59B6;
            case "REPORT_DENIED", "STAFF_QUIT" -> 0x95A5A6;
            case "STAFF_JOIN" -> 0x57F287;
            default -> 0xF39C12;
        };
    }

    private static String label(String action) {
        String s = action.toLowerCase(Locale.ROOT).replace('_', ' ');
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private static String stamp(long millis) {
        long s = millis / 1000;
        return "<t:" + s + ":F> \u2022 <t:" + s + ":R>";
    }

    /** One staff action as an embed in the staff-logs channel. */
    public void activity(StaffLog.Entry e, int points) {
        if (!enabled()) return;
        String url = activityUrl();
        if (url.isEmpty()) return;
        List<String> ignored = plugin.getConfig().getStringList("discord.ignored-actions");
        if (ignored.contains(e.action())) return;

        Embed em = new Embed().title(emoji(e.action()) + " " + label(e.action()))
                .color(color(e.action()))
                .timestamp(e.time())
                .field("Staff", Embed.md(e.staffName()), true);
        if (e.targetName() != null && !e.targetName().equals("-") && !e.targetName().isEmpty()) {
            em.field(e.target() == null ? "Subject" : "Player", Embed.md(e.targetName()), true);
        }
        if (e.detail() != null && !e.detail().isEmpty()) em.field("Details", Embed.md(e.detail()), false);
        em.field("When", stamp(e.time()), false);
        em.footer(points > 0 ? "Staffix \u2022 +" + points + " points" : "Staffix");
        submit("POST", url, payload(em, false)).thenAccept(r -> {
            if (!r.ok()) warn("staff log", r);
        });
    }

    /** Staff members coming online / going offline. */
    public void staffPresence(Player p, boolean joined) {
        if (!enabled() || !plugin.getConfig().getBoolean("discord.log-staff-join-quit", true)) return;
        String url = activityUrl();
        if (url.isEmpty()) return;
        long now = System.currentTimeMillis();
        String action = joined ? "STAFF_JOIN" : "STAFF_QUIT";
        Embed em = new Embed().title(emoji(action) + " " + (joined ? "Staff joined" : "Staff left"))
                .color(color(action)).timestamp(now)
                .field("Staff", Embed.md(p.getName()), true);
        if (joined) {
            sessions.put(p.getUniqueId(), now);
        } else {
            Long since = sessions.remove(p.getUniqueId());
            if (since != null) em.field("Online for", Durations.span(now - since), true);
        }
        em.field("When", stamp(now), false).footer("Staffix");
        submit("POST", url, payload(em, false)).thenAccept(r -> {
            if (!r.ok()) warn("staff join/leave", r);
        });
    }

    // ------------------------------------------------------------ leaderboard channel

    /** Edit the live leaderboard message, or create it the first time (or if somebody deleted it). */
    public void updateBoard(Embed e) {
        if (!enabled()) return;
        String url = boardUrl();
        if (url.isEmpty()) return;
        String id = plugin.leaderboard().messageId();
        if (id.isEmpty()) {
            createBoard(url, e);
            return;
        }
        submit("PATCH", url + "/messages/" + id, payload(e, true)).thenAccept(r -> {
            if (r.code() == 404) createBoard(url, e);
            else if (!r.ok()) warn("leaderboard update", r);
        });
    }

    private void createBoard(String url, Embed e) {
        submit("POST", url + "?wait=true", payload(e, false)).thenAccept(r -> {
            if (!r.ok()) {
                warn("leaderboard post", r);
                return;
            }
            Matcher m = MESSAGE_ID.matcher(r.body());
            if (m.find()) plugin.leaderboard().setMessageId(m.group(1));
        });
    }

    /** A normal message in the leaderboard channel (the weekly winners). */
    public void winners(Embed e) {
        if (!enabled()) return;
        String url = boardUrl();
        if (url.isEmpty()) return;
        submit("POST", url, payload(e, false)).thenAccept(r -> {
            if (!r.ok()) warn("weekly winners", r);
        });
    }

    // ------------------------------------------------------------ setup helpers

    /** /staffix discord test */
    public void test(CommandSender to) {
        if (!enabled()) {
            to.sendMessage(Text.parse("<red>discord.enabled is false in config.yml. Set it to true, then /staffix reload."));
            return;
        }
        String act = activityUrl(), board = boardUrl();
        if (act.isEmpty() && board.isEmpty()) {
            to.sendMessage(Text.parse("<red>No valid webhook URL found. Paste your Discord webhook links into config.yml (discord section), then /staffix reload."));
            return;
        }
        report(to, "Staff logs channel", act, new Embed().title("\u2705 Staffix is connected").color(0x2ECC71)
                .timestamp(System.currentTimeMillis()).description("Staff actions will be posted in this channel.").footer("Staffix"));
        report(to, "Leaderboard channel", board, new Embed().title("\u2705 Staffix is connected").color(0x2ECC71)
                .timestamp(System.currentTimeMillis()).description("The weekly staff leaderboard will appear in this channel.").footer("Staffix"));
        if (!board.isEmpty()) plugin.leaderboard().pushNow();
    }

    private void report(CommandSender to, String name, String url, Embed e) {
        if (url.isEmpty()) {
            to.sendMessage(Text.parse("<gray>" + name + ": <yellow>not set (skipped)"));
            return;
        }
        submit("POST", url, payload(e, false)).thenAccept(r -> plugin.runLater(() -> to.sendMessage(Text.parse(
                "<gray>" + name + ": " + (r.ok() ? "<green>OK - check Discord"
                        : "<red>failed (HTTP " + r.code() + ") - is the link correct and not deleted?")))));
    }

    public void shutdown() {
        worker.shutdown();
        try {
            worker.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
