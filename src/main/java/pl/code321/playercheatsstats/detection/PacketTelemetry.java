package pl.code321.playercheatsstats.detection;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Bounded, per-player packet telemetry. It deliberately produces measurements,
 * not cheat verdicts: server plugins cannot reconstruct all client-side physics
 * from a movement packet stream alone.
 *
 * One state object is synchronized per UUID because PacketEvents callbacks may
 * run away from the Bukkit thread. No Bukkit API is touched here.
 */
public final class PacketTelemetry {
    private final long windowMillis;
    private final int rateThreshold;
    private final int requiredHighWindows;
    private final long cooldownMillis;
    private final ConcurrentMap<UUID, PlayerWindow> players = new ConcurrentHashMap<>();

    public PacketTelemetry(long windowMillis, int rateThreshold,
                           int requiredHighWindows, long cooldownMillis) {
        if (windowMillis < 100 || rateThreshold < 1 || requiredHighWindows < 1 || cooldownMillis < 0) {
            throw new IllegalArgumentException("Invalid packet telemetry configuration");
        }
        this.windowMillis = windowMillis;
        this.rateThreshold = rateThreshold;
        this.requiredHighWindows = requiredHighWindows;
        this.cooldownMillis = cooldownMillis;
    }

    /**
     * Adds one movement packet and returns a stable snapshot of its measurements.
     * Timestamp is monotonic milliseconds (for example System.nanoTime()/1_000_000).
     */
    public Snapshot record(UUID uuid, long timestamp, boolean hasPosition,
                           double x, double y, double z, boolean hasRotation,
                           float yaw, float pitch) {
        if (uuid == null) throw new IllegalArgumentException("uuid cannot be null");
        PlayerWindow state = players.computeIfAbsent(uuid, ignored -> new PlayerWindow(timestamp));
        synchronized (state) {
            if (timestamp < state.lastTimestamp) {
                state.reset(timestamp);
            }
            state.totalPackets++;
            state.windowPackets++;

            if (hasPosition && finite(x, y, z)) {
                if (state.hasPosition) {
                    double dx = x - state.x;
                    double dy = y - state.y;
                    double dz = z - state.z;
                    double horizontal = Math.hypot(dx, dz);
                    state.maxHorizontalDelta = Math.max(state.maxHorizontalDelta, horizontal);
                    state.maxVerticalDelta = Math.max(state.maxVerticalDelta, Math.abs(dy));
                    if (horizontal < 1.0E-7 && Math.abs(dy) < 1.0E-7) {
                        state.duplicatePositionPackets++;
                    }
                }
                state.x = x;
                state.y = y;
                state.z = z;
                state.hasPosition = true;
            }

            if (hasRotation && Float.isFinite(yaw) && Float.isFinite(pitch)) {
                if (state.hasRotation) {
                    float yawDelta = Math.abs(wrap(yaw - state.yaw));
                    float pitchDelta = Math.abs(pitch - state.pitch);
                    state.maxYawDelta = Math.max(state.maxYawDelta, yawDelta);
                    state.maxPitchDelta = Math.max(state.maxPitchDelta, pitchDelta);
                }
                state.yaw = yaw;
                state.pitch = pitch;
                state.hasRotation = true;
            }

            state.lastTimestamp = timestamp;
            int rate = 0;
            boolean sustained = false;
            long elapsed = timestamp - state.windowStarted;
            if (elapsed >= windowMillis) {
                rate = packetsPerSecond(state.windowPackets, elapsed);
                if (rate >= rateThreshold) state.highWindows++;
                else state.highWindows = 0;

                if (state.highWindows >= requiredHighWindows && timestamp >= state.cooldownUntil) {
                    sustained = true;
                    state.highWindows = 0;
                    state.cooldownUntil = timestamp + cooldownMillis;
                }
                state.windowStarted = timestamp;
                state.windowPackets = 0;
            }

            return new Snapshot(state.totalPackets, rate, state.highWindows,
                    state.duplicatePositionPackets, state.maxHorizontalDelta,
                    state.maxVerticalDelta, state.maxYawDelta, state.maxPitchDelta, sustained);
        }
    }

    public void forget(UUID uuid) {
        if (uuid != null) players.remove(uuid);
    }

    public int trackedPlayers() {
        return players.size();
    }

    public static int packetsPerSecond(long packets, long elapsedMillis) {
        if (packets <= 0 || elapsedMillis <= 0) return 0;
        double rate = packets * 1000.0 / elapsedMillis;
        return rate >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(rate);
    }

    public static float wrap(float angle) {
        float value = angle % 360.0f;
        if (value >= 180.0f) value -= 360.0f;
        if (value < -180.0f) value += 360.0f;
        return value;
    }

    private static boolean finite(double x, double y, double z) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
    }

    public record Snapshot(long totalPackets, int packetsPerSecond, int consecutiveHighWindows,
                           long duplicatePositionPackets, double maxHorizontalDelta,
                           double maxVerticalDelta, float maxYawDelta, float maxPitchDelta,
                           boolean sustainedBurst) {}

    private static final class PlayerWindow {
        private long windowStarted;
        private long lastTimestamp;
        private long totalPackets;
        private long windowPackets;
        private int highWindows;
        private long cooldownUntil;
        private boolean hasPosition;
        private double x, y, z;
        private boolean hasRotation;
        private float yaw, pitch;
        private long duplicatePositionPackets;
        private double maxHorizontalDelta, maxVerticalDelta;
        private float maxYawDelta, maxPitchDelta;

        private PlayerWindow(long now) {
            windowStarted = now;
            lastTimestamp = now;
        }

        private void reset(long now) {
            windowStarted = now;
            lastTimestamp = now;
            windowPackets = 0;
            highWindows = 0;
            hasPosition = false;
            hasRotation = false;
        }
    }
}
