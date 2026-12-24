package pl.code321.playercheatsstats.anticheat;

import net.kyori.adventure.text.Component;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;
import pl.code321.playercheatsstats.model.CategoryScore;
import pl.code321.playercheatsstats.model.ProfileData;
import pl.code321.playercheatsstats.player.PlayerManager;

import java.io.File;
import java.io.IOException;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Optional automatic punishment layer. Disabled by default and isolated from
 * the passive statistics/evidence pipeline.
 */
public final class AnticheatManager {
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration settings;
    private final Set<UUID> checksInFlight = ConcurrentHashMap.newKeySet();
    private final Set<UUID> punished = ConcurrentHashMap.newKeySet();

    public AnticheatManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "anticheat.yml");
        if (!file.exists()) {
            plugin.saveResource("anticheat.yml", false);
        }
        this.settings = YamlConfiguration.loadConfiguration(file);
    }

    public boolean isEnabled() {
        return settings.getBoolean("enabled", false);
    }

    public synchronized boolean setEnabled(boolean enabled) {
        settings.set("enabled", enabled);
        try {
            settings.save(file);
            return true;
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save anticheat.yml", exception);
            settings.set("enabled", !enabled);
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
        int qualifying = 0;
        for (CategoryScore category : score.categories().values()) {
            if (category.score() >= categoryScore && category.evidenceCount() >= evidencePerCategory) {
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

        String reason = settings.getString("punishment.reason",
                "PlayerCHEATSstats Anticheat: repeated high-confidence detections");
        int days = Math.max(1, settings.getInt("punishment.ban-days", 7));
        Date expiry = new Date(System.currentTimeMillis() + days * 86_400_000L);
        try {
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), reason, expiry, "PlayerCHEATSstats");
            punished.add(uuid);
            player.kick(Component.text(reason));
            plugin.getLogger().warning("Anticheat issued a " + days + "-day ban to " + player.getName()
                    + " (score=" + profile.score().score() + ", confidence="
                    + profile.score().confidence() + "%).");
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Anticheat could not punish " + player.getName(), exception);
        }
    }
}
