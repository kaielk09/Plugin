package pl.code321.playercheatsstats.anticheat;

import net.kyori.adventure.text.Component;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;
import pl.code321.playercheatsstats.model.AnomalyType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Fast enforcement path. It consumes detector events directly and does not wait
 * for asynchronous database/profile aggregation before reacting.
 */
public final class AnticheatManager {
    private static final long WINDOW_MILLIS = 10_000L;

    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration settings;
    private final ConcurrentHashMap<UUID, Deque<Signal>> recent = new ConcurrentHashMap<>();
    private final Set<UUID> punishedThisSession = ConcurrentHashMap.newKeySet();
    private volatile boolean enabled;

    public AnticheatManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "anticheat.yml");
        if (!file.exists()) {
            plugin.saveResource("anticheat.yml", false);
        }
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

    /**
     * Called synchronously by the detection engine as soon as a detector fires.
     * Multiple independent detector types are required to avoid banning for one
     * noisy check or a single lag spike.
     */
    public void recordDetection(Player player, AnomalyType type, String details, long detectedAt) {
        if (!enabled || player == null || type == null || !player.isOnline()
                || player.hasPermission("playercheatsstats.anticheat.bypass")) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> recordDetection(player, type, details, detectedAt));
            return;
        }

        UUID uuid = player.getUniqueId();
        Deque<Signal> signals = recent.computeIfAbsent(uuid, ignored -> new ArrayDeque<>());
        while (!signals.isEmpty() && detectedAt - signals.peekFirst().time() > WINDOW_MILLIS) {
            signals.removeFirst();
        }
        signals.addLast(new Signal(type, detectedAt));

        Set<AnomalyType> distinct = new HashSet<>();
        int points = 0;
        for (Signal signal : signals) {
            distinct.add(signal.type());
            points += signal.type().severity() >= 0.75 ? 3 : 2;
        }

        int requiredPoints = Math.max(4, settings.getInt("thresholds.instant-points", 6));
        int requiredTypes = Math.max(2, settings.getInt("thresholds.instant-distinct-types", 2));
        if (points >= requiredPoints && distinct.size() >= requiredTypes) {
            punish(player, distinct, points, details);
            recent.remove(uuid);
        }
    }

    private synchronized void punish(Player player, Set<AnomalyType> types, int points, String details) {
        UUID uuid = player.getUniqueId();
        if (!enabled || !player.isOnline() || punishedThisSession.contains(uuid)
                || player.hasPermission("playercheatsstats.anticheat.bypass")) {
            return;
        }

        int previousBans = settings.getInt("punishment-history." + uuid + ".count", 0);
        int days = previousBans == 0
                ? Math.max(1, settings.getInt("punishment.first-ban-days", 7))
                : previousBans == 1
                ? Math.max(1, settings.getInt("punishment.second-ban-days", 8))
                : Math.max(1, settings.getInt("punishment.repeat-ban-days", 20));
        String reason = settings.getString("punishment.reason", "Cheat");
        Date expires = new Date(System.currentTimeMillis() + days * 86_400_000L);

        try {
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), reason, expires, "PlayerCHEATSstats");
            settings.set("punishment-history." + uuid + ".count", previousBans + 1);
            settings.set("punishment-history." + uuid + ".last-name", player.getName());
            settings.set("punishment-history." + uuid + ".last-ban", System.currentTimeMillis());
            settings.set("punishment-history." + uuid + ".last-days", days);
            settings.save(file);
            punishedThisSession.add(uuid);
            player.kick(Component.text(reason));
            plugin.getLogger().warning("Anticheat banned " + player.getName() + " for " + days
                    + " days; points=" + points + ", checks=" + types + ", details=" + safe(details));
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Anticheat could not persist or issue a ban for "
                    + player.getName(), exception);
        }
    }

    private static String safe(String value) {
        if (value == null) return "";
        String clean = value.replace('\n', ' ').replace('\r', ' ');
        return clean.substring(0, Math.min(240, clean.length()));
    }

    private record Signal(AnomalyType type, long time) {}
}
