package pl.code321.playercheatsstats.anticheat;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.model.CategoryScore;
import pl.code321.playercheatsstats.model.Evidence;
import pl.code321.playercheatsstats.model.ProfileData;
import pl.code321.playercheatsstats.player.PlayerManager;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Automatic punishment layer; ban history is keyed by UUID and survives restarts. */
public final class AnticheatManager {
    private static final String BAN_SOURCE = "PlayerCHEATSStats AntiCheat";
    private final JavaPlugin plugin;
    private final File settingsFile;
    private final YamlConfiguration settings;
    private final File historyFile;
    private final YamlConfiguration banHistory;
    private volatile boolean enabled;
    private final Set<UUID> checksInFlight = ConcurrentHashMap.newKeySet();
    private final Set<UUID> pendingChecks = ConcurrentHashMap.newKeySet();
    private final Set<UUID> punished = ConcurrentHashMap.newKeySet();

    public AnticheatManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.settingsFile = new File(plugin.getDataFolder(), "anticheat.yml");
        if (!settingsFile.exists()) plugin.saveResource("anticheat.yml", false);
        this.settings = YamlConfiguration.loadConfiguration(settingsFile);
        this.enabled = settings.getBoolean("enabled", false);
        migrateLegacyThresholds();
        this.historyFile = new File(plugin.getDataFolder(), "anticheat-bans.yml");
        this.banHistory = YamlConfiguration.loadConfiguration(historyFile);
    }

    public boolean isEnabled() { return enabled; }

    /** Clear the per-session duplicate-punishment guard after a player reconnects. */
    public void onJoin(UUID uuid) {
        if (uuid != null) punished.remove(uuid);
    }

    public synchronized boolean setEnabled(boolean enabled) {
        settings.set("enabled", enabled);
        try {
            settings.save(settingsFile);
            this.enabled = enabled;
            return true;
        } catch (IOException exception) {
            settings.set("enabled", this.enabled);
            plugin.getLogger().log(Level.SEVERE, "Could not save anticheat.yml", exception);
            return false;
        }
    }

    public void evaluate(PlayerManager players, UUID uuid) {
        if (!isEnabled()) return;
        if (!checksInFlight.add(uuid)) {
            pendingChecks.add(uuid);
            return;
        }
        players.load(uuid).whenComplete((optional, error) -> {
            checksInFlight.remove(uuid);
            if (error == null && optional != null && optional.isPresent() && plugin.isEnabled()) {
                ProfileData profile = optional.get();
                if (qualifies(profile)) {
                    Bukkit.getScheduler().runTask(plugin, () -> punishIfStillEligible(profile));
                }
            }
            // Evidence may arrive while a database read is in flight. Do not lose that
            // trigger: schedule one fresh profile read after the current read completes.
            if (pendingChecks.remove(uuid) && isEnabled() && plugin.isEnabled()) {
                evaluate(players, uuid);
            }
        });
    }

    private void migrateLegacyThresholds() {
        boolean changed = false;
        changed |= migrateInt("thresholds.overall-score", 97, 75);
        changed |= migrateInt("thresholds.confidence", 95, 55);
        changed |= migrateInt("thresholds.minimum-observations", 500, 50);
        changed |= migrateInt("thresholds.independent-categories", 3, 2);
        changed |= migrateInt("thresholds.category-score", 85, 65);
        changed |= migrateInt("thresholds.evidence-per-category", 6, 2);
        changed |= migrateInt("thresholds.distinct-types-per-category", 2, 1);
        if (!changed) return;
        try {
            settings.save(settingsFile);
            plugin.getLogger().info("Migrated old anticheat thresholds to the evidence-based defaults.");
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save migrated anticheat thresholds.", exception);
        }
    }

    private boolean migrateInt(String path, int oldDefault, int newDefault) {
        if (settings.getInt(path, oldDefault) != oldDefault) return false;
        settings.set(path, newDefault);
        return true;
    }

    private boolean qualifies(ProfileData profile) {
        if (profile == null || !isEnabled()) return false;
        var thresholds = new AnticheatDecisionPolicy.Thresholds(
                settings.getInt("thresholds.overall-score", 75),
                settings.getInt("thresholds.confidence", 55),
                settings.getLong("thresholds.minimum-observations", 50),
                Math.max(1, settings.getInt("thresholds.independent-categories", 2)),
                settings.getInt("thresholds.category-score", 65),
                Math.max(1, settings.getInt("thresholds.evidence-per-category", 2)),
                Math.max(1, settings.getInt("thresholds.distinct-types-per-category", 1)),
                Math.max(60L, settings.getLong("thresholds.recent-window-seconds", 900)));
        return AnticheatDecisionPolicy.qualifies(profile, thresholds, System.currentTimeMillis());
    }

    private void punishIfStillEligible(ProfileData profile) {
        UUID uuid = profile.profile().uuid();
        if (!isEnabled() || punished.contains(uuid)) return;
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline() || player.hasPermission("playercheatsstats.anticheat.bypass")) return;
        if (!qualifies(profile)) return;
        long recentWindow = Math.max(60L, settings.getLong("thresholds.recent-window-seconds", 900)) * 1000L;
        long cutoff = System.currentTimeMillis() - recentWindow;
        Evidence primaryEvidence = profile.evidence().stream().filter(item -> item.time() >= cutoff)
                .max(Comparator.comparingDouble(item -> item.impact() > 0 ? item.impact() : item.severity() * item.quality()))
                .orElse(null);
        String cheatName = primaryEvidence == null ? "Suspicious behavior" : cheatName(primaryEvidence.type());
        int previousBans = banHistory.getInt("players." + uuid + ".count", banHistory.getInt("players." + uuid, 0));
        int banNumber = previousBans + 1;
        int days = BanEscalationPolicy.daysForBanNumber(banNumber);
        long detectedAt = primaryEvidence == null ? System.currentTimeMillis() : primaryEvidence.time();
        String detectionDetails = primaryEvidence == null ? "Wykryto podejrzane zachowanie." : primaryEvidence.context();
        String source = settings.getString("punishment.source", BAN_SOURCE);
        String reason = BanMessageFormatter.format(cheatName, detectedAt, days, banNumber, source, detectionDetails);
        banHistory.set("players." + uuid, null); // migrate the former scalar counter to a structured record
        banHistory.set("players." + uuid + ".count", banNumber);
        banHistory.set("players." + uuid + ".last.detected-at", detectedAt);
        banHistory.set("players." + uuid + ".last.cheat", cheatName);
        banHistory.set("players." + uuid + ".last.details", detectionDetails);
        banHistory.set("players." + uuid + ".last.days", days);
        banHistory.set("players." + uuid + ".last.source", source);
        banHistory.set("players." + uuid + ".last.ban-number", banNumber);
        try {
            banHistory.save(historyFile);
        } catch (IOException exception) {
            banHistory.set("players." + uuid + ".count", previousBans);
            plugin.getLogger().log(Level.SEVERE, "Could not persist anticheat ban history; ban cancelled.", exception);
            return;
        }
        try {
            player.ban(reason, Duration.ofDays(days), source, true);
            punished.add(uuid);
            plugin.getLogger().warning(source + " issued ban #" + banNumber + " (" + days + " days) to " + player.getName()
                    + "; detection=" + cheatName + ", score=" + profile.score().score()
                    + ", confidence=" + profile.score().confidence() + "%.");
        } catch (RuntimeException exception) {
            banHistory.set("players." + uuid + ".count", previousBans);
            try { banHistory.save(historyFile); } catch (IOException rollbackError) { exception.addSuppressed(rollbackError); }
            plugin.getLogger().log(Level.SEVERE, "Anticheat could not punish " + player.getName(), exception);
        }
    }

    private static String cheatName(AnomalyType type) {
        return switch (type) {
            case SPEED_SUSTAINED, COBWEB_SPEED -> "Speed";
            case HOVER, IMPOSSIBLE_ASCENT -> "Fly";
            case PACKET_RATE_BURST -> "Timer / abnormal packet cadence";
            case INVALID_MOVEMENT_PACKET, INVALID_ROTATION_PACKET -> "BadPackets / invalid movement data";
            case REACH, HIT_OUTSIDE_VIEW, OCCLUDED_HIT -> "Reach / combat";
            case HIGH_ATTACK_RATE, REGULAR_ATTACKS -> "AutoClicker / combat";
            case MULTI_TARGET -> "KillAura / multi-target";
            case AIM_SNAP, AIM_CONSTANT_STEP, AIM_CONSTANT_PITCH_STEP, AIM_LOCK -> "AimAssist";
            case PLACE_RATE, SCAFFOLD_PATTERN -> "Scaffold / fast placement";
            case FAST_INVENTORY, TOTEM_REPLACE_FAST -> "Inventory automation";
            case FAST_BREAK, HIDDEN_ORE_RATIO -> "Mining automation";
            case CRYSTAL_USE_BURST, ANCHOR_USE_BURST, TOTEM_BURST -> "Combat automation";
            case FAR_INTERACTION -> "Reach / interaction";
            case REGULAR_INTERACTION, BASELINE_DEVIATION, REPETITIVE_ACTIONS -> "Suspicious behavior";
            case GRIM_MOVEMENT, GRIM_COMBAT, GRIM_AIM, GRIM_INTERACTION, GRIM_MINING, GRIM_MISC -> "Grim AC detection";
        };
    }
}