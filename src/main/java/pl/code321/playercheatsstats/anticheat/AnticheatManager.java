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

/**
 * Automatic punishment layer. It is intentionally separate from passive
 * statistics; ban history is keyed by UUID and survives restarts.
 */
public final class AnticheatManager {
    private static final String BAN_SOURCE = "PlayerCHEATSStats AntiCheat";

    private final JavaPlugin plugin;
    private final File settingsFile;
    private final YamlConfiguration settings;
    private final File historyFile;
    private final YamlConfiguration banHistory;
    private volatile boolean enabled;
    private final Set<UUID> checksInFlight = ConcurrentHashMap.newKeySet();
    private final Set<UUID> punished = ConcurrentHashMap.newKeySet();

    public AnticheatManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.settingsFile = new File(plugin.getDataFolder(), "anticheat.yml");
        if (!settingsFile.exists()) plugin.saveResource("anticheat.yml", false);
        this.settings = YamlConfiguration.loadConfiguration(settingsFile);
        this.enabled = settings.getBoolean("enabled", false);

        this.historyFile = new File(plugin.getDataFolder(), "anticheat-bans.yml");
        this.banHistory = YamlConfiguration.loadConfiguration(historyFile);
    }

    public boolean isEnabled() {
        return enabled;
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
        if (!isEnabled() || !checksInFlight.add(uuid)) return;
        players.load(uuid).whenComplete((optional, error) -> {
            checksInFlight.remove(uuid);
            if (error != null || optional == null || optional.isEmpty() || !plugin.isEnabled()) return;
            ProfileData profile = optional.get();
            if (!qualifies(profile)) return;
            Bukkit.getScheduler().runTask(plugin, () -> punishIfStillEligible(profile));
        });
    }

    private boolean qualifies(ProfileData profile) {
        if (profile == null || !isEnabled()) return false;
        var score = profile.score();
        if (score.score() < settings.getInt("thresholds.overall-score", 97)) return false;
        if (score.confidence() < settings.getInt("thresholds.confidence", 95)) return false;
        if (score.observations() < settings.getLong("thresholds.minimum-observations", 500)) return false;

        int requiredCategories = Math.max(2, settings.getInt("thresholds.independent-categories", 3));
        int categoryScore = settings.getInt("thresholds.category-score", 85);
        int evidencePerCategory = settings.getInt("thresholds.evidence-per-category", 6);
        long recentWindow = Math.max(60L, settings.getLong("thresholds.recent-window-seconds", 900))
                * 1000L;
        long cutoff = System.currentTimeMillis() - recentWindow;
        Map<Category, Set<AnomalyType>> recentTypes = new EnumMap<>(Category.class);
        Map<Category, Integer> recentCounts = new EnumMap<>(Category.class);
        for (Evidence item : profile.evidence()) {
            if (item.time() < cutoff) continue;
            recentCounts.merge(item.category(), 1, Integer::sum);
            recentTypes.computeIfAbsent(item.category(), ignored -> EnumSet.noneOf(AnomalyType.class))
                    .add(item.type());
        }

        int distinctTypes = Math.max(2, settings.getInt("thresholds.distinct-types-per-category", 2));
        int qualifying = 0;
        for (CategoryScore category : score.categories().values()) {
            if (category.score() >= categoryScore
                    && recentCounts.getOrDefault(category.category(), 0) >= evidencePerCategory
                    && recentTypes.getOrDefault(category.category(), Set.of()).size() >= distinctTypes) {
                qualifying++;
            }
        }
        return qualifying >= requiredCategories;
    }

    private void punishIfStillEligible(ProfileData profile) {
        UUID uuid = profile.profile().uuid();
        if (!isEnabled() || punished.contains(uuid)) return;
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()
                || player.hasPermission("playercheatsstats.anticheat.bypass")) return;
        if (!qualifies(profile)) return;

        long recentWindow = Math.max(60L, settings.getLong("thresholds.recent-window-seconds", 900))
                * 1000L;
        long cutoff = System.currentTimeMillis() - recentWindow;
        Evidence primaryEvidence = profile.evidence().stream()
                .filter(item -> item.time() >= cutoff)
                .max(Comparator.comparingDouble(item -> item.impact() > 0
                        ? item.impact() : item.severity() * item.quality()))
                .orElse(null);
        String cheatName = primaryEvidence == null
                ? "Suspicious behavior" : cheatName(primaryEvidence.type());

        int previousBans = banHistory.getInt("players." + uuid, 0);
        int banNumber = previousBans + 1;
        int days = BanEscalationPolicy.daysForBanNumber(banNumber);
        String reason = "Cheat detected: " + cheatName + " | Ban #" + banNumber
                + " | Duration: " + days + " days";

        // Persist the escalation count before issuing the ban. If persistence fails,
        // do not punish: otherwise a restart could silently reset the escalation.
        banHistory.set("players." + uuid, banNumber);
        try {
            banHistory.save(historyFile);
        } catch (IOException exception) {
            banHistory.set("players." + uuid, previousBans);
            plugin.getLogger().log(Level.SEVERE, "Could not persist anticheat ban history; ban cancelled.", exception);
            return;
        }

        try {
            player.ban(reason, Duration.ofDays(days), BAN_SOURCE, true);
            punished.add(uuid);
            plugin.getLogger().warning(BAN_SOURCE + " issued ban #" + banNumber + " (" + days
                    + " days) to " + player.getName() + "; detection=" + cheatName
                    + ", score=" + profile.score().score()
                    + ", confidence=" + profile.score().confidence() + "%.");
        } catch (RuntimeException exception) {
            banHistory.set("players." + uuid, previousBans);
            try {
                banHistory.save(historyFile);
            } catch (IOException rollbackError) {
                exception.addSuppressed(rollbackError);
            }
            plugin.getLogger().log(Level.SEVERE, "Anticheat could not punish " + player.getName(), exception);
        }
    }

    private static String cheatName(AnomalyType type) {
        return switch (type) {
            case SPEED_SUSTAINED, COBWEB_SPEED -> "Speed";
            case HOVER, IMPOSSIBLE_ASCENT -> "Fly";
            case PACKET_RATE_BURST -> "Timer / abnormal packet cadence";
            case INVALID_MOVEMENT_PACKET -> "Invalid movement packet / BadPackets";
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
        };
    }
}
