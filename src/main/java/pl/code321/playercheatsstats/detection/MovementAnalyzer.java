package pl.code321.playercheatsstats.detection;

import com.cryptomorin.xseries.XAttribute;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.BoundingBox;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;
import pl.code321.playercheatsstats.anticheat.detectors.FlightCheck;
import pl.code321.playercheatsstats.anticheat.detectors.VerticalMotionCheck;
import pl.code321.playercheatsstats.anticheat.detectors.MovementSpeedCheck;
import pl.code321.playercheatsstats.anticheat.detectors.CobwebSpeedCheck;

public class MovementAnalyzer {
    private static final String[] SPECIAL_BLOCKS = {"ICE", "SLIME", "HONEY", "_BED", "SOUL_", "BUBBLE", "WATER",
            "LAVA", "LADDER", "VINE", "SCAFFOLDING", "POWDER_SNOW", "COBWEB"};

    private final DetectionEngine engine;
    private final double maxSpeed;
    private final double maxCobwebSpeed;

    MovementAnalyzer(DetectionEngine engine, ConfigurationManager config) {
        this.engine = engine;
        this.maxSpeed = Math.min(12.0, config.threshold("max-speed", 8.0));
        this.maxCobwebSpeed = Math.max(1.0, Math.min(8.0, config.threshold("max-cobweb-speed", 3.2)));
    }

    public void exempt(Player player, long millis) {
        PlayerState state = engine.state(player);
        if (state != null) state.grace(millis);
    }

    public boolean move(Player player, Location from, Location to) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.MOVEMENT) || from.getWorld() != to.getWorld()) return false;
        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double dz = to.getZ() - from.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal == 0 && dy == 0) return false;
        state.minuteDistance += horizontal;

        long now = System.currentTimeMillis();
        if (exemptByMechanics(player)) {
            state.grace(1500);
            return false;
        }
        if (now < state.graceUntil) return false;

        int surroundings = surroundings(player);
        boolean supported = (surroundings & 1) != 0;
        boolean specialPhysics = (surroundings & 2) != 0;
        boolean inCobweb = (surroundings & 4) != 0;

        if (inCobweb) {
            state.hoverTicks = 0;
            state.airRise = 0;
            state.windowDistance = 0;
            state.windowStart = now;
            state.fastWindows = 0;
            trackCobwebSpeed(player, state, horizontal, now);
            return false;
        }
        state.cobwebDistance = 0;
        state.cobwebWindowStart = now;
        state.cobwebFastWindows = 0;

        if (specialPhysics) {
            state.grace(1500);
            return false;
        }

        boolean blockMovement = false;
        if (supported) {
            state.hoverTicks = 0;
            state.airRise = 0;
        } else {
            if (Math.abs(dy) < 0.03) state.hoverTicks++;
            else state.hoverTicks = Math.max(0, state.hoverTicks - 1);
            if (dy > 0) state.airRise += dy;
            if (FlightCheck.detect(state.hoverTicks, dy, false)) {
                state.observe(Category.MOVEMENT);
                engine.flag(player, state, AnomalyType.HOVER, "Brak podparcia i niemal stała wysokość przez " + state.hoverTicks + " pomiarów ruchu");
                state.hoverTicks = 0;
                blockMovement = true;
            }
            double allowedRise = 1.6 + amplifier(player, "jump_boost") * 0.9;
            if (VerticalMotionCheck.detect(state.airRise, allowedRise + 0.5)) {
                state.observe(Category.MOVEMENT);
                engine.flag(player, state, AnomalyType.IMPOSSIBLE_ASCENT, String.format(Locale.ROOT,
                        "Wzniesienie bez podparcia: %.2f bloku; oczekiwany limit: %.2f bloku", state.airRise, allowedRise));
                state.airRise = 0;
                blockMovement = true;
            }
        }

        state.windowDistance += horizontal;
        long elapsed = now - state.windowStart;
        if (elapsed < 1000) {
            if (blockMovement) {
                state.windowDistance = 0;
                state.windowStart = now;
                state.fastWindows = 0;
                state.airRise = 0;
            }
            return blockMovement;
        }
        if (elapsed < 1500) {
            state.observe(Category.MOVEMENT);
            double speed = state.windowDistance / (elapsed / 1000.0);
            double limit = limit(player);
            state.fastWindows = MovementSpeedCheck.detect(speed, limit) ? state.fastWindows + 1 : 0;
            if (state.fastWindows >= 2) {
                engine.flag(player, state, AnomalyType.SPEED_SUSTAINED, String.format(Locale.ROOT,
                        "Prędkość %.1f bloku/s przekracza limit %.1f bloku/s przez 2 kolejne pomiary", speed, limit));
                state.fastWindows = 0;
                blockMovement = true;
            }
        }
        state.windowStart = now;
        state.windowDistance = 0;
        if (blockMovement) {
            state.fastWindows = 0;
            state.airRise = 0;
        }
        return blockMovement;
    }

    private void trackCobwebSpeed(Player player, PlayerState state, double horizontal, long now) {
        state.cobwebDistance += horizontal;
        long elapsed = now - state.cobwebWindowStart;
        if (elapsed < 1000) return;
        if (elapsed > 1500) {
            state.cobwebDistance = 0;
            state.cobwebWindowStart = now;
            state.cobwebFastWindows = 0;
            return;
        }

        state.observe(Category.MOVEMENT);
        double speed = state.cobwebDistance / (elapsed / 1000.0);
        double attributeFactor = 1.0;
        var attribute = XAttribute.of("movement_speed").map(XAttribute::get).map(player::getAttribute).orElse(null);
        if (attribute != null) attributeFactor = Math.max(1.0, attribute.getValue() / 0.1);
        double weavingFactor = amplifier(player, "weaving") > 0 ? 2.0 : 1.0;
        double allowed = maxCobwebSpeed * attributeFactor * weavingFactor;

        if (CobwebSpeedCheck.detect(speed, allowed + 1.5)) {
            engine.flag(player, state, AnomalyType.COBWEB_SPEED, String.format(Locale.ROOT,
                    "[EXTREME_COBWEB] Prędkość %.2f bloku/s wewnątrz pajęczyny; konserwatywny limit: %.2f bloku/s; "
                            + "efekt Weaving: %s", speed, allowed, weavingFactor > 1 ? "tak" : "nie"));
            state.cobwebFastWindows = 0;
        } else {
            state.cobwebFastWindows = CobwebSpeedCheck.detect(speed, allowed) ? state.cobwebFastWindows + 1 : 0;
            if (state.cobwebFastWindows >= 2) {
                engine.flag(player, state, AnomalyType.COBWEB_SPEED, String.format(Locale.ROOT,
                        "Prędkość %.2f bloku/s wewnątrz pajęczyny przekracza limit %.2f bloku/s przez 2 pomiary",
                        speed, allowed));
                state.cobwebFastWindows = 0;
            }
        }
        state.cobwebDistance = 0;
        state.cobwebWindowStart = now;
    }

    private static boolean exemptByMechanics(Player player) {
        GameMode mode = player.getGameMode();
        return mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR || player.getAllowFlight() || player.isFlying()
                || player.isGliding() || player.isRiptiding() || player.isInsideVehicle() || player.isSwimming()
                || player.isInWater() || player.isClimbing() || player.isDead()
                || amplifier(player, "levitation") > 0 || amplifier(player, "slow_falling") > 0
                || amplifier(player, "dolphins_grace") > 0;
    }

    /** Bit 0: supported; bit 1: special physics nearby; bit 2: intersects cobweb. */
    private static int surroundings(Player player) {
        BoundingBox box = player.getBoundingBox();
        var world = player.getWorld();
        boolean supported = false;
        boolean special = false;
        boolean cobweb = false;
        int feet = (int) Math.floor(box.getMinY());
        int head = (int) Math.floor(box.getMaxY());
        for (int x = (int) Math.floor(box.getMinX() - 0.3); x <= (int) Math.floor(box.getMaxX() + 0.3); x++) {
            for (int z = (int) Math.floor(box.getMinZ() - 0.3); z <= (int) Math.floor(box.getMaxZ() + 0.3); z++) {
                for (int y = feet - 2; y <= feet + 1; y++) {
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) return 3;
                    var block = world.getBlockAt(x, y, z);
                    String name = block.getType().name();
                    for (String token : SPECIAL_BLOCKS) {
                        if (name.contains(token)) {
                            special = true;
                            break;
                        }
                    }
                    if (name.equals("COBWEB") && y >= feet && y <= head
                            && x + 1 > box.getMinX() && x < box.getMaxX()
                            && z + 1 > box.getMinZ() && z < box.getMaxZ()) cobweb = true;
                    if (y <= feet && !block.isPassable() && block.getBoundingBox().getMaxY() >= box.getMinY() - 0.6) {
                        supported = true;
                    }
                }
            }
        }
        boolean onEntity = !supported && !player.getNearbyEntities(0.5, 1, 0.5).isEmpty();
        return (supported || onEntity ? 1 : 0) | (special ? 2 : 0) | (cobweb ? 4 : 0);
    }

    private double limit(Player player) {
        double factor = 1;
        var attribute = XAttribute.of("movement_speed").map(XAttribute::get).map(player::getAttribute).orElse(null);
        if (attribute != null) factor = Math.max(1, attribute.getValue() / 0.13);
        factor = Math.max(factor, player.getWalkSpeed() / 0.2);
        return maxSpeed * factor;
    }

    private static int amplifier(Player player, String key) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.getType().getKey().getKey().equals(key)) return effect.getAmplifier() + 1;
        }
        return 0;
    }
}