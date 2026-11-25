// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix;

import dev.staffix.command.StaffCommands;
import dev.staffix.data.DataManager;
import dev.staffix.data.PlayerData;
import dev.staffix.data.Punishment;
import dev.staffix.data.Snapshot;
import dev.staffix.listener.FreezeListener;
import dev.staffix.listener.ActivityListener;
import dev.staffix.listener.HistoryListener;
import dev.staffix.listener.PlayerListener;
import dev.staffix.listener.StaffModeListener;
import dev.staffix.manager.CombatTracker;
import dev.staffix.manager.FreezeManager;
import dev.staffix.manager.PunishmentService;
import dev.staffix.discord.DiscordHook;
import dev.staffix.manager.ActivityLog;
import dev.staffix.manager.Leaderboard;
import dev.staffix.manager.PlayerHistory;
import dev.staffix.manager.PromptManager;
import dev.staffix.manager.StaffChat;
import dev.staffix.manager.StaffLog;
import dev.staffix.manager.ReportManager;
import dev.staffix.manager.RoleManager;
import dev.staffix.manager.SnapshotManager;
import dev.staffix.manager.StaffModeManager;
import dev.staffix.menu.MenuConfig;
import dev.staffix.menu.MenuListener;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Staffix extends JavaPlugin {
    private DataManager data;
    private SnapshotManager snapshots;
    private PunishmentService punishments;
    private FreezeManager freeze;
    private StaffModeManager staffMode;
    private CombatTracker combat;
    private ReportManager reports;
    private RoleManager roles;
    private PromptManager prompts;
    private StaffLog staffLog;
    private ActivityLog activity;
    private PlayerHistory transactions, spawners;
    private StaffChat staffChat;
    private DiscordHook discord;
    private Leaderboard leaderboard;
    private MenuConfig menus;
    private BukkitTask snapshotTask, indexTask, combatTask, logTask, boardTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        menus = new MenuConfig(this);
        data = new DataManager(this);
        snapshots = new SnapshotManager(this);
        combat = new CombatTracker(this);
        reports = new ReportManager(this);
        roles = new RoleManager(this);
        prompts = new PromptManager(this);
        discord = new DiscordHook(this);
        leaderboard = new Leaderboard(this);
        staffLog = new StaffLog(this);
        activity = new ActivityLog(this);
        transactions = new PlayerHistory(this, "transactions", "transactions.max-entries");
        spawners = new PlayerHistory(this, "spawners", "spawners.max-entries");
        staffChat = new StaffChat(this);
        punishments = new PunishmentService(this);
        freeze = new FreezeManager(this);
        staffMode = new StaffModeManager(this);

        Perms.registerAll(this);

        Bukkit.getPluginManager().registerEvents(new MenuListener(), this);
        Bukkit.getPluginManager().registerEvents(prompts, this);
        Bukkit.getPluginManager().registerEvents(staffChat, this);
        Bukkit.getPluginManager().registerEvents(new ActivityListener(this), this);
        Bukkit.getPluginManager().registerEvents(new HistoryListener(this), this);
        Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);
        Bukkit.getPluginManager().registerEvents(new FreezeListener(this), this);
        Bukkit.getPluginManager().registerEvents(new StaffModeListener(this), this);

        StaffCommands cmds = new StaffCommands(this);
        for (String name : new String[]{"staff", "punish", "spectator", "freeze", "unfreeze", "staffban", "staffmute", "staffunban",
                "staffunmute", "punishhistory", "alts", "invsnap", "deathsnap", "liveinv", "staffix", "report", "reports", "warn", "kick", "sc", "stafftop", "transactions", "spawner"}) {
            PluginCommand c = getCommand(name);
            if (c != null) {
                c.setExecutor(cmds);
                c.setTabCompleter(cmds);
            }
        }

        // players already online (e.g. /reload)
        for (Player p : Bukkit.getOnlinePlayers()) {
            roles.apply(p);
            data.recordJoin(p);
        }
        startTasks();
        getLogger().info("Staffix " + getPluginMeta().getVersion() + " enabled (roles, reports, warn/kick). /staff manage is available to operators.");
    }

    @Override
    public void onDisable() {
        stopTasks();
        if (staffMode != null) staffMode.leaveAll();   // first, so their "left staff mode" entries are saved too
        if (staffLog != null) staffLog.flushNow();
        if (activity != null) activity.flushNow();
        if (transactions != null) transactions.flushNow();
        if (spawners != null) spawners.flushNow();
        if (leaderboard != null) leaderboard.saveNow();
        if (roles != null) roles.removeAll();
        if (freeze != null) freeze.stop();
        if (data != null) data.shutdown();
        if (discord != null) discord.shutdown();       // lets the last embeds go out
    }

    private void startTasks() {
        stopTasks();
        long ticks = Math.max(1, getConfig().getLong("snapshots.interval-minutes", 15)) * 60L * 20L;
        snapshotTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) snapshots.take(p, Snapshot.PERIODIC);
        }, ticks, ticks);
        indexTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            data.flushIndex();
            for (Player p : Bukkit.getOnlinePlayers()) data.save(data.get(p.getUniqueId()));
        }, 20L * 60, 20L * 60 * 5);
        freeze.start();
        combatTask = Bukkit.getScheduler().runTaskTimer(this, combat::tick, 20L, 20L);
        boardTask = Bukkit.getScheduler().runTaskTimer(this, leaderboard::tick, 20L * 30, 20L * 60);
        Bukkit.getScheduler().runTaskLater(this, leaderboard::pushNow, 20L * 10);
        logTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            staffLog.flush();
            activity.flush();
            transactions.flush();
            spawners.flush();
        }, 20L * 60, 20L * 60);
    }

    private void stopTasks() {
        if (snapshotTask != null) snapshotTask.cancel();
        if (indexTask != null) indexTask.cancel();
        if (combatTask != null) combatTask.cancel();
        if (logTask != null) logTask.cancel();
        if (boardTask != null) boardTask.cancel();
    }

    public void reload() {
        reloadConfig();
        menus.load();
        Perms.registerAll(this);
        startTasks();
    }

    // ------------------------------------------------------------ accessors

    public DataManager data() { return data; }
    public SnapshotManager snapshots() { return snapshots; }
    public PunishmentService punishments() { return punishments; }
    public FreezeManager freeze() { return freeze; }
    public StaffModeManager staffMode() { return staffMode; }
    public CombatTracker combat() { return combat; }
    public ReportManager reports() { return reports; }
    public RoleManager roles() { return roles; }
    public PromptManager prompts() { return prompts; }
    public StaffLog staffLog() { return staffLog; }
    public ActivityLog activity() { return activity; }
    public PlayerHistory transactions() { return transactions; }
    public PlayerHistory spawners() { return spawners; }
    public StaffChat staffChat() { return staffChat; }
    public DiscordHook discord() { return discord; }
    public Leaderboard leaderboard() { return leaderboard; }
    public MenuConfig menus() { return menus; }

    // ------------------------------------------------------------ messaging

    public Component msg(String key, Map<String, String> ph) {
        String prefix = getConfig().getString("prefix", "");
        String body = getConfig().getString("messages." + key, "<red>Missing message: " + key);
        return Text.parse(prefix + body, ph);
    }

    public void send(CommandSender to, String key, Map<String, String> ph) {
        to.sendMessage(msg(key, ph));
    }

    public void send(CommandSender to, String key) {
        send(to, key, Map.of());
    }

    /** Message every online player with staffix.notify, plus the console. */
    public void notifyStaff(String key, Map<String, String> ph) {
        Component c = msg(key, ph);
        for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission(Perms.NOTIFY)) p.sendMessage(c);
        Bukkit.getConsoleSender().sendMessage(c);
    }

    /** Alert everyone who may open /reports (click to open it), plus the console. */
    public void notifyReports(String key, Map<String, String> ph) {
        Component c = msg(key, ph).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/reports"));
        for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission(Perms.REPORTS)) p.sendMessage(c);
        Bukkit.getConsoleSender().sendMessage(msg(key, ph));
    }

    public String date(long millis) {
        return Util.date(getConfig().getString("date-format", "yyyy-MM-dd HH:mm"), millis);
    }

    public void runLater(Runnable r) {
        Bukkit.getScheduler().runTask(this, r);
    }

    // ------------------------------------------------------------ placeholders

    public Map<String, String> placeholders(UUID uuid, String name) {
        PlayerData d = data.get(uuid, name);
        Map<String, String> ph = new HashMap<>();
        ph.put("player", name);
        ph.put("online", Bukkit.getPlayer(uuid) != null ? "Yes" : "No");
        ph.put("ban", d.isBanned() ? "Yes - " + describe(d.activeBan) : "No");
        ph.put("mute", d.isMuted() ? "Yes - " + describe(d.activeMute) : "No");
        ph.put("frozen", d.frozen ? "Yes" : "No");
        ph.put("alts", String.valueOf(data.linked(uuid).size()));
        int open = reports.openAgainst(uuid);
        ph.put("reports", open == 0 ? "None" : open + " open");
        ph.put("reports-total", String.valueOf(reports.history(uuid).size()));
        ph.put("interval", String.valueOf(getConfig().getLong("snapshots.interval-minutes", 15)));
        return ph;
    }

    public String describe(Punishment p) {
        if (p == null) return "None";
        if (p.expires < 0) return p.offenceName + " (Permanent)";
        return p.offenceName + " (" + Durations.span(p.expires - System.currentTimeMillis()) + " left)";
    }

    public Set<String> offenceIds(String kind) {
        var sec = getConfig().getConfigurationSection(Perms.section(kind));
        return sec == null ? Set.of() : sec.getKeys(false);
    }
}
