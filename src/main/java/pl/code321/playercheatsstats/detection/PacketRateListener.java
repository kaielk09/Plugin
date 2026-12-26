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

import pl.code321.playercheatsstats.anticheat.detectors.PacketPositionCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PacketRotationCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PacketRateCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PacketBurstCheck;
import java.util.UUID;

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
    private final PacketTelemetry telemetry = new PacketTelemetry(WINDOW_MS, RATE_THRESHOLD, REQUIRED_WINDOWS, 15_000L);

    public PacketRateListener(JavaPlugin plugin, DetectionEngine engine) {
        this.plugin = plugin;
        this.engine = engine;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) return;
        UUID uuid = event.getUser().getUUID();
        if (uuid == null) return;

        boolean hasPosition = false, hasRotation = false;
        double x = 0, y = 0, z = 0;
        float yaw = 0, pitch = 0;
        try {
            WrapperPlayClientPlayerFlying movement = new WrapperPlayClientPlayerFlying(event);

            if (movement.hasPositionChanged()) {
                hasPosition = true;
                var position = movement.getLocation();
                x = position.getX(); y = position.getY(); z = position.getZ();
                if (isInvalidPosition(x, y, z)) {
                    event.setCancelled(true);
                    final double invalidX = x, invalidY = y, invalidZ = z;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!plugin.isEnabled()) return;
                        Player player = Bukkit.getPlayer(uuid);
                        if (player != null && player.isOnline()) engine.invalidMovementPacket(player, invalidX, invalidY, invalidZ);
                    });
                    return;
                }
            }

            if (movement.hasRotationChanged()) {
                hasRotation = true;
                var position = movement.getLocation();
                yaw = position.getYaw(); pitch = position.getPitch();
                if (isInvalidRotation(yaw, pitch)) {
                    event.setCancelled(true);
                    final float invalidYaw = yaw, invalidPitch = pitch;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!plugin.isEnabled()) return;
                        Player player = Bukkit.getPlayer(uuid);
                        if (player != null && player.isOnline()) engine.invalidRotationPacket(player, invalidYaw, invalidPitch);
                    });
                    return;
                }
            }
        } catch (RuntimeException malformedPacket) {
            // Version mismatches or malformed wrappers must not crash the network thread.
            return;
        }

        long now = System.nanoTime() / 1_000_000L;
        PacketTelemetry.Snapshot snapshot = telemetry.record(
                uuid, now, hasPosition, x, y, z, hasRotation, yaw, pitch);
        if (snapshot.sustainedBurst()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!plugin.isEnabled()) return;
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) engine.packetRateBurst(player, snapshot.packetsPerSecond());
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

    public void forget(UUID uuid) { telemetry.forget(uuid); }

    /** Keep per-player packet windows bounded when players disconnect. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

}
