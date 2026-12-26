package pl.code321.playercheatsstats.detection;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Conservative geometry-based Scaffold detector. Repeated high-confidence patterns
 * are blocked at HIGHEST priority; a single placement is never cancelled.
 */
public final class PlacementPatternAnalyzer {
    private static final long WINDOW_MS = 4_000L;
    private static final long COOLDOWN_MS = 12_000L;
    private static final int REQUIRED_PLACEMENTS = 9;

    private final DetectionEngine engine;
    private final Map<UUID, ArrayDeque<Long>> recentScaffoldLikePlacements = new HashMap<>();
    private final Map<UUID, Long> cooldownUntil = new HashMap<>();

    PlacementPatternAnalyzer(DetectionEngine engine) {
        this.engine = engine;
    }

    public boolean place(Player player, Block placedBlock) {
        PlayerState state = engine.state(player);
        if (state == null || placedBlock == null || !engine.enabled(Category.INTERACTION)) return false;
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) return false;

        var velocity = player.getVelocity();
        double horizontalSpeed = Math.hypot(velocity.getX(), velocity.getZ());
        var location = player.getLocation();
        double dx = placedBlock.getX() + 0.5 - location.getX();
        double dz = placedBlock.getZ() + 0.5 - location.getZ();
        double horizontalDistance = Math.hypot(dx, dz);
        double verticalOffset = placedBlock.getY() + 0.5 - location.getY();
        var direction = location.getDirection();
        double directionLength = Math.hypot(direction.getX(), direction.getZ());
        double behindDot = directionLength < 1.0e-6 || horizontalDistance < 1.0e-6
                ? 1.0
                : (dx * direction.getX() + dz * direction.getZ())
                    / (horizontalDistance * directionLength);

        if (!isScaffoldLikeGeometry(horizontalSpeed, horizontalDistance, verticalOffset, behindDot)) return false;

        long now = System.currentTimeMillis();
        ArrayDeque<Long> times = recentScaffoldLikePlacements.computeIfAbsent(
                player.getUniqueId(), ignored -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() > WINDOW_MS) times.removeFirst();
        times.addLast(now);

        if (times.size() >= REQUIRED_PLACEMENTS && now >= cooldownUntil.getOrDefault(player.getUniqueId(), 0L)) {
            state.observe(Category.INTERACTION);
            engine.flag(player, state, AnomalyType.SCAFFOLD_PATTERN,
                    "Powtarzalna geometria stawiania bloków za graczem podczas ruchu: "
                            + times.size() + " podobnych umieszczeń w 4 s; sygnał Scaffold, "
                            + "który może też wystąpić przy legalnym mostkowaniu");
            times.clear();
            cooldownUntil.put(player.getUniqueId(), now + COOLDOWN_MS);
            return true;
        }
        return false;
    }

    static boolean isScaffoldLikeGeometry(double horizontalSpeed, double horizontalDistance,
                                          double verticalOffset, double behindDot) {
        return Double.isFinite(horizontalSpeed) && Double.isFinite(horizontalDistance)
                && Double.isFinite(verticalOffset) && Double.isFinite(behindDot)
                && horizontalSpeed >= 0.09
                && horizontalDistance >= 0.15 && horizontalDistance <= 1.55
                && verticalOffset >= -1.5 && verticalOffset <= 0.15
                && behindDot <= -0.20;
    }

    public void quit(UUID uuid) {
        recentScaffoldLikePlacements.remove(uuid);
        cooldownUntil.remove(uuid);
    }
}
