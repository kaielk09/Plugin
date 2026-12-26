package pl.code321.playercheatsstats.detection;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import pl.code321.playercheatsstats.anticheat.detectors.PacketPositionCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PacketRotationCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PacketRateCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PacketBurstCheck;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Read-only PacketEvents adapter. It records movement packet cadence and
 * rejects structurally invalid movement/rotation values. A Timer-like cadence signal
 * requires five consecutive elevated one-second windows; it is evidence only, not a
 * standalone punishment or packet-cancellation rule.
 * Packet callbacks run on network threads; Bukkit and detection state are
 * accessed only after scheduling back onto the server thread.
 */
public final class PacketRateListener implements PacketListener, Listener {
    private static final long WINDOW_MS = 1_000L;
    private static final int RATE_THRESHOLD = 24;
    private static final int REQUIRED_WINDOWS = 5;

    private final JavaPlugin plugin;
    private final DetectionEngine engine;
    private final Map<UUID, Window> windows = new ConcurrentHashMap<>();

    public PacketRateListener(JavaPlugin plugin, DetectionEngine engine) {
        this.plugin = plugin;
        this.engine = engine;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) return;
        UUID uuid = event.getUser().getUUID();
        if (uuid == null) return;

        try {
            WrapperPlayClientPlayerFlying movement = new WrapperPlayClientPlayerFlying(event);

            if (movement.hasPositionChanged()) {
                var position = movement.getLocation();
                double x = position.getX(), y = position.getY(), z = position.getZ();
                if (isInvalidPosition(x, y, z)) {
                    event.setCancelled(true);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!plugin.isEnabled()) return;
                        Player player = Bukkit.getPlayer(uuid);
                        if (player != null && player.isOnline()) engine.invalidMovementPacket(player, x, y, z);
                    });
                    return;
                }
            }

            if (movement.hasRotationChanged()) {
                var position = movement.getLocation();
                float yaw = position.getYaw(), pitch = position.getPitch();
                if (isInvalidRotation(yaw, pitch)) {
                    event.setCancelled(true);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!plugin.isEnabled()) return;
                        Player player = Bukkit.getPlayer(uuid);
                        if (player != null && player.isOnline()) engine.invalidRotationPacket(player, yaw, pitch);
                    });
                    return;
                }
            }
        } catch (RuntimeException malformedPacket) {
            // Version mismatches or malformed wrappers must not crash the network thread.
            return;
        }

        long now = System.nanoTime() / 1_000_000L;
        Window window = windows.computeIfAbsent(uuid, ignored -> new Window(now));
        int rate = -1;
        synchronized (window) {
            long elapsed = now - window.startedAt;
            if (elapsed >= WINDOW_MS) {
                rate = packetsPerSecond(window.count, elapsed);
                window.startedAt = now;
                window.count = 0;
                if (rate >= RATE_THRESHOLD) window.highWindows++;
                else window.highWindows = 0;
                if (PacketBurstCheck.detect(window.highWindows, REQUIRED_WINDOWS) && now >= window.cooldownUntil) {
                    window.highWindows = 0;
                    window.cooldownUntil = now + 15_000L;
                } else {
                    rate = -1;
                }
            }
            window.count++;
        }

        if (rate >= RATE_THRESHOLD) {
            final int observedRate = rate;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!plugin.isEnabled()) return;
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) engine.packetRateBurst(player, observedRate);
            });
        }
    }

    static boolean isRateSuspicious(int packetsPerSecond) { return PacketRateCheck.detect(packetsPerSecond, RATE_THRESHOLD - 1); }

    /** Normalize packet counts by the real elapsed time instead of assuming exact one-second windows. */
    static int packetsPerSecond(int packets, long elapsedMillis) {
        if (packets <= 0 || elapsedMillis <= 0) return 0;
        return (int) Math.round(packets * 1000.0 / elapsedMillis);
    }

    static boolean isInvalidPosition(double x, double y, double z) {
        return !PacketPositionCheck.detect(x, y, z);
    }

    static boolean isInvalidRotation(float yaw, float pitch) {
        return !PacketRotationCheck.detect(yaw, pitch);
    }

    public void forget(UUID uuid) { windows.remove(uuid); }

    /** Keep per-player packet windows bounded when players disconnect. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

    private static final class Window {
        private long startedAt;
        private int count;
        private int highWindows;
        private long cooldownUntil;

        private Window(long startedAt) { this.startedAt = startedAt; }
    }
}
