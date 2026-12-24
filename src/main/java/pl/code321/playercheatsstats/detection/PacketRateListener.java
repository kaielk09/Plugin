package pl.code321.playercheatsstats.detection;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Read-only PacketEvents adapter. It records only movement packet cadence.
 * Packet callbacks run on network threads; Bukkit and detection state are
 * accessed only after scheduling back onto the server thread.
 */
public final class PacketRateListener extends PacketListenerAbstract {
    private static final int WINDOW_MS = 1_000;
    private static final int RATE_THRESHOLD = 60;
    private static final int REQUIRED_WINDOWS = 3;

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

        // Reject only structurally impossible world coordinates immediately.
        // Ordinary high packet rates are recorded, never cancelled, to avoid punishing lag bursts.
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
                        if (player != null && player.isOnline()) {
                            engine.invalidMovementPacket(player, x, y, z);
                        }
                    });
                    return;
                }
            }
        } catch (RuntimeException malformedPacket) {
            // PacketEvents/server version mismatches must not crash the network thread.
            return;
        }

        long now = System.currentTimeMillis();
        Window window = windows.computeIfAbsent(uuid, ignored -> new Window(now));
        int rate = -1;
        synchronized (window) {
            if (now - window.startedAt >= WINDOW_MS) {
                rate = window.count;
                window.startedAt = now;
                window.count = 0;
                if (rate >= RATE_THRESHOLD) window.highWindows++;
                else window.highWindows = 0;
                if (window.highWindows >= REQUIRED_WINDOWS && now >= window.cooldownUntil) {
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
                if (player != null && player.isOnline()) {
                    engine.packetRateBurst(player, observedRate);
                }
            });
        }
    }

    static boolean isRateSuspicious(int packetsPerSecond) { return packetsPerSecond >= RATE_THRESHOLD; }

    static boolean isInvalidPosition(double x, double y, double z) {
        return !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(x) > 30_000_000D || Math.abs(z) > 30_000_000D
                || Math.abs(y) > 2_000_000_000D;
    }

    public void forget(UUID uuid) {
        windows.remove(uuid);
    }

    private static final class Window {
        private long startedAt;
        private int count;
        private int highWindows;
        private long cooldownUntil;

        private Window(long startedAt) {
            this.startedAt = startedAt;
        }
    }
}
