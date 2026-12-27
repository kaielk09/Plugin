package pl.code321.playercheatsstats;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.alt.AltAccountManager;
import pl.code321.playercheatsstats.anticheat.AnticheatManager;
import pl.code321.playercheatsstats.anticheat.GrimDetectionBridge;
import ac.grim.grimac.platform.bukkit.GrimACBukkitLoaderPlugin;
import pl.code321.playercheatsstats.api.ApiManager;
import pl.code321.playercheatsstats.baseline.BaselineManager;
import pl.code321.playercheatsstats.command.PcsCommand;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.database.DatabaseManager;
import pl.code321.playercheatsstats.detection.DetectionEngine;
import pl.code321.playercheatsstats.detection.DetectionListener;
import pl.code321.playercheatsstats.evidence.EvidenceManager;
import pl.code321.playercheatsstats.gui.GuiManager;
import pl.code321.playercheatsstats.history.HistoryManager;
import pl.code321.playercheatsstats.player.PlayerManager;
import pl.code321.playercheatsstats.report.ReportManager;
import pl.code321.playercheatsstats.replay.ReplayManager;
import pl.code321.playercheatsstats.score.SuspicionScoreManager;

import java.io.File;
import java.sql.SQLException;
import java.util.logging.Level;

public class PlayerCheatsStatsPlugin extends JavaPlugin {
    private DatabaseManager database;
    private DetectionEngine engine;
    private GuiManager gui;
    private ReplayManager replays;
    private ReportManager reports;
    private AnticheatManager anticheat;
    private GrimACBukkitLoaderPlugin grimLoader;
    private GrimDetectionBridge grimDetectionBridge;
    private boolean grimStarted;
    // Kept as Object so the PacketEvents adapter can be stopped cleanly.
    private Object packetEventsBridge;

    @Override
    public void onLoad() {
        try {
            grimLoader = new GrimACBukkitLoaderPlugin(this);
            grimLoader.load();
            getLogger().info("Embedded Grim AC loaded; flags will be sent to the PlayerCHEATSStats panel.");
        } catch (Throwable error) {
            grimLoader = null;
            getLogger().log(Level.SEVERE,
                    "Could not load embedded Grim AC. Check that PacketEvents is installed and compatible.", error);
        }
    }

    @Override
    public void onEnable() {
        if (grimLoader == null) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ConfigurationManager config = new ConfigurationManager(this);
        try {
            database = new DatabaseManager(new File(getDataFolder(), config.database().getString("file", "data.db")),
                    config.database().getInt("queue-size", 5000), getLogger());
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Cannot open the database", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        anticheat = new AnticheatManager(this);
        SuspicionScoreManager scores = new SuspicionScoreManager(config.scoreSettings());
        EvidenceManager evidence = new EvidenceManager(database, scores,
                Math.min(5L, config.analytics().getLong("score.evidence-cooldown-seconds", 5)) * 1000,
                config.database().getInt("max-evidence-loaded", 500));
        HistoryManager history = new HistoryManager();
        AltAccountManager alts = new AltAccountManager(config.privacy().getBoolean("alt-analysis", true));
        reports = new ReportManager(new File(getDataFolder(), "reports"), config);
        PlayerManager players = new PlayerManager(database, evidence, history, alts, scores, reports);

        replays = new ReplayManager(this);
        engine = new DetectionEngine(this, config, players, evidence, new BaselineManager(database), replays, anticheat);
        grimDetectionBridge = new GrimDetectionBridge(engine);
        grimDetectionBridge.start();
        try {
            grimLoader.start();
            grimStarted = true;
        } catch (Throwable error) {
            getLogger().log(Level.SEVERE, "Embedded Grim AC could not start; disabling PlayerCHEATSStats.", error);
            getServer().getPluginManager().disablePlugin(this);
            database.close();
            return;
        }
        startOptionalPacketEvents();
        gui = new GuiManager(this, config, players, engine, reports, replays);
        new ApiManager(this, players);

        getServer().getPluginManager().registerEvents(new DetectionListener(engine), this);
        getServer().getPluginManager().registerEvents(gui, this);
        PcsCommand command = new PcsCommand(this, config, players, gui, anticheat);
        var registered = getCommand("playercheatsstats");
        registered.setExecutor(command);
        registered.setTabCompleter(command);
        Bukkit.getOnlinePlayers().forEach(engine::join);

        Runnable purge = () -> {
            long now = System.currentTimeMillis();
            long day = 86_400_000L;
            long evidenceDays = config.privacy().getLong("evidence-retention-days", 60);
            long historyDays = config.privacy().getLong("history-retention-days", 60);
            long ipDays = config.privacy().getLong("ip-retention-days", 30);
            database.submit(c -> {
                history.purge(c, now - evidenceDays * day, now - historyDays * day, now - ipDays * day);
                return null;
            });
        };
        Bukkit.getScheduler().runTaskTimer(this, purge, 100L, 20L * 60 * 60 * 6);

        long backupTicks = Math.max(5, config.database().getInt("backup-minutes", 60)) * 1200L;
        int backupsToKeep = Math.max(1, config.database().getInt("backups-to-keep", 12));
        File backupDirectory = new File(getDataFolder(), "backups");
        Bukkit.getScheduler().runTaskTimer(this, () ->
                database.backup(backupDirectory, backupsToKeep).exceptionally(error -> {
                    getLogger().log(Level.WARNING, "Scheduled database backup failed", error);
                    return null;
                }), 20L, backupTicks);

        // Maintenance is serialized with normal reads/writes by the database worker.
        Bukkit.getScheduler().runTaskTimer(this, () ->
                database.checkpoint().exceptionally(error -> {
                    getLogger().log(Level.WARNING, "SQLite WAL checkpoint failed", error);
                    return "failed";
                }), 20L * 10, 20L * 30 * 60);
        Bukkit.getScheduler().runTaskTimer(this, () ->
                database.optimize().exceptionally(error -> {
                    getLogger().log(Level.WARNING, "SQLite optimize failed", error);
                    return null;
                }), 20L * 60 * 10, 20L * 60 * 60 * 6);

        database.diagnostics().thenAccept(info -> getLogger().info("SQLite: " + info))
                .exceptionally(error -> {
                    getLogger().log(Level.WARNING, "Could not read SQLite diagnostics", error);
                    return null;
                });

        database.integrityCheck().thenAccept(result -> {
            if (!"ok".equalsIgnoreCase(result)) {
                getLogger().severe("SQLite integrity check reported: " + result);
            } else {
                getLogger().info("SQLite integrity check passed.");
            }
        }).exceptionally(error -> {
            getLogger().log(Level.SEVERE, "SQLite integrity check failed", error);
            return null;
        });
    }

    /**
     * Load the optional PacketEvents adapter only after confirming the dependency is
     * enabled. Reflection keeps PacketEvents classes out of this plugin's startup
     * linkage, so servers without PacketEvents can still load the plugin safely.
     */
    private void startOptionalPacketEvents() {
        if (!getServer().getPluginManager().isPluginEnabled("packetevents")) {
            getLogger().warning("PacketEvents is not installed. Packet-only checks are unavailable; Paper analysis remains active.");
            return;
        }
        try {
            Class<?> bridgeType = Class.forName(
                    "pl.code321.playercheatsstats.detection.PacketEventsBridge", true, getClass().getClassLoader());
            Object bridge = bridgeType.getConstructor(JavaPlugin.class, DetectionEngine.class)
                    .newInstance(this, engine);
            bridgeType.getMethod("start").invoke(bridge);
            packetEventsBridge = bridge;
            getLogger().info("PacketEvents adapter enabled: validated movement packets and cadence monitoring.");
        } catch (ReflectiveOperationException | LinkageError exception) {
            packetEventsBridge = null;
            getLogger().log(Level.WARNING,
                    "PacketEvents is present but its adapter could not start; packet-only checks are unavailable.", exception);
        }
    }

    private void stopOptionalPacketEvents() {
        Object bridge = packetEventsBridge;
        packetEventsBridge = null;
        if (bridge == null) return;
        try {
            bridge.getClass().getMethod("close").invoke(bridge);
        } catch (ReflectiveOperationException | LinkageError exception) {
            getLogger().log(Level.WARNING, "Could not stop the optional PacketEvents adapter cleanly.", exception);
        }
    }

    @Override
    public void onDisable() {
        stopOptionalPacketEvents();
        if (grimDetectionBridge != null) {
            grimDetectionBridge.stop();
            grimDetectionBridge = null;
        }
        if (grimStarted && grimLoader != null) {
            try {
                grimLoader.stop();
            } catch (Throwable error) {
                getLogger().log(Level.WARNING, "Could not stop embedded Grim AC cleanly.", error);
            }
            grimStarted = false;
        }
        if (gui != null) gui.closeAll();
        if (engine != null) engine.shutdown();
        if (replays != null) replays.shutdown();
        if (reports != null) reports.close();
        if (database != null) database.close();
    }
}