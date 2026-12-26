package pl.code321.playercheatsstats.anticheat;

import net.kyori.adventure.text.Component;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.model.CategoryScore;
import pl.code321.playercheatsstats.model.ProfileData;
import pl.code321.playercheatsstats.player.PlayerManager;

import java.io.File;
import java.io.IOException;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Optional automatic punishment layer, isolated from passive statistics and evidence collection. */
public final class AnticheatManager {
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration settings;
    private volatile boolean enabled;
    private final Set<UUID> checksInFlight = ConcurrentHashMap.newKeySet();
    private final Set<UUID> punished = ConcurrentHashMap.newKeySet();

    public AnticheatManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "anticheat.yml");
        if (!file.exists()) plugin.saveResource("anticheat.yml", false);
        this.settings = YamlConfiguration.loadConfiguration(file);
        this.enabled = settings.getBoolean("enabled", false);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public synchronized boolean setEnabled(boolean enabled) {
        settings.set("enabled", enabled);
        try {
            settings.save(file);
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
        if (score.score() < settings.getInt("thresholds.overall-score", 92)) return false;
        if (score.confidence() < settings.getInt("thresholds.confidence", 90)) return false;
        if (score.observations() < settings.getLong("thresholds.minimum-observations", 150)) return false;

        int requiredCategories = Math.max(2, settings.getInt("thresholds.independent-categories", 3));
        int categoryScore = settings.getInt("thresholds.category-score", 82);
        int evidencePerCategory = settings.getInt("thresholds.evidence-per-category", 4);
        long recentWindow = Math.max(60L, settings.getLong("thresholds.recent-window-seconds", 900))
                * 1000L;
        long cutoff = System.currentTimeMillis() - recentWindow;
        Map<Category, Set<AnomalyType>> recentTypes = new EnumMap<>(Category.class);
        Map<Category, Integer> recentCounts = new EnumMap<>(Category.class);
        for (var item : profile.evidence()) {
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

        String reason = settings.getString("punishment.reason",
                "PlayerCHEATSstats Anticheat: repeated high-confidence detections");
        String historyPath = "punishment-history." + uuid + ".count";
        int previousBans = Math.max(0, settings.getInt(historyPath, 0));
        int days = previousBans == 0 ? 7 : previousBans == 1 ? 8 : 20;
        Date expiry = new Date(System.currentTimeMillis() + days * 86_400_000L);
        try {
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), reason, expiry, "PlayerCHEATSstats");
            settings.set(historyPath, previousBans + 1);
            settings.set("punishment-history." + uuid + ".last-name", player.getName());
            settings.set("punishment-history." + uuid + ".last-ban", System.currentTimeMillis());
            try {
                settings.save(file);
            } catch (IOException saveError) {
                plugin.getLogger().log(Level.SEVERE, "Ban was issued, but punishment history could not be saved", saveError);
            }
            punished.add(uuid);
            player.kick(Component.text(reason));
            plugin.getLogger().warning("Anticheat issued a " + days + "-day ban to " + player.getName()
                    + " (previous bans=" + previousBans + ", score=" + profile.score().score()
                    + ", confidence=" + profile.score().confidence() + "%).");
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Anticheat could not punish " + player.getName(), exception);
        }
    }
}
