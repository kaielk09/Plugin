package pl.code321.playercheatsstats.detection;

import com.cryptomorin.xseries.XAttribute;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;

public class CombatAnalyzer {
    private final DetectionEngine engine;
    private final int maxCps;
    private final double reachTolerance;

    CombatAnalyzer(DetectionEngine engine, ConfigurationManager config) {
        this.engine = engine;
        this.maxCps = (int) config.threshold("max-clicks-per-second", 20);
        this.reachTolerance = config.threshold("reach-tolerance", 0.6);
    }

    public void swing(Player player) {
        PlayerState state = engine.state(player);
        // Arm swings while digging are not clicks on targets.
        if (state == null || !engine.enabled(Category.COMBAT) || state.digBlock != null) return;
        long now = System.currentTimeMillis();
        state.swings.addLast(now);
        PlayerState.trim(state.swings, now, 3000);
        if (state.swings.size() > maxCps * 3 && now - state.lastAttack < 3000) {
            engine.flag(player, state, AnomalyType.HIGH_ATTACK_RATE,
                    "clicks=" + state.swings.size() + " in 3s");
            state.swings.clear();
        }
    }

    public void attack(Player player, Entity target) {
        PlayerState state = engine.state(player);
        if (state == null) return;
        long now = System.currentTimeMillis();
        state.minuteAttacks++;
        engine.aim().attack(player, state, target, now);
        if (!engine.enabled(Category.COMBAT)) return;
        state.observe(Category.COMBAT);

        long interval = now - state.lastAttack;
        state.lastAttack = now;
        if (interval > 40 && interval < 1000) {
            PlayerState.push(state.attackIntervals, interval, 30);
            if (state.attackIntervals.size() == 30 && Stats.variation(state.attackIntervals) < 0.035) {
                engine.flag(player, state, AnomalyType.REGULAR_ATTACKS, String.format(Locale.ROOT,
                        "30 intervals, variation=%.3f", Stats.variation(state.attackIntervals)));
                state.attackIntervals.clear();
            }
        }

        PlayerState.trim(state.recentHits, now, 100);
        if (state.recentHits.isEmpty()) state.recentTargets.clear();
        state.recentHits.addLast(now);
        state.recentTargets.add(target.getUniqueId());
        if (state.recentTargets.size() >= 3) {
            engine.flag(player, state, AnomalyType.MULTI_TARGET, "targets=" + state.recentTargets.size() + " within 100ms");
            state.recentTargets.clear();
        }

        if (player.getGameMode() == GameMode.CREATIVE) return;
        Vector eye = player.getEyeLocation().toVector();
        BoundingBox box = target.getBoundingBox();
        Vector closest = new Vector(
                Math.max(box.getMinX(), Math.min(eye.getX(), box.getMaxX())),
                Math.max(box.getMinY(), Math.min(eye.getY(), box.getMaxY())),
                Math.max(box.getMinZ(), Math.min(eye.getZ(), box.getMaxZ())));
        double distance = eye.distance(closest);
        double range = XAttribute.of("entity_interaction_range").map(XAttribute::get).map(player::getAttribute)
                .map(a -> a.getValue()).orElse(3.0);
        // Latency lets a moving target be further away on the server than on the attacker's screen.
        double allowed = range + reachTolerance + Math.min(1.5, player.getPing() / 200.0)
                + target.getVelocity().length();
        if (distance > allowed) {
            state.reachHits.addLast(now);
            PlayerState.trim(state.reachHits, now, 60_000);
            if (state.reachHits.size() >= 3) {
                engine.flag(player, state, AnomalyType.REACH, String.format(Locale.ROOT,
                        "distance=%.2f allowed=%.2f, 3 hits within 60s", distance, allowed));
                state.reachHits.clear();
            }
        }

        Vector toCenter = box.getCenter().subtract(eye);
        if (distance > 1.5 && toCenter.lengthSquared() > 0) {
            double angle = Math.toDegrees(player.getEyeLocation().getDirection().angle(toCenter));
            if (angle > 100) {
                engine.flag(player, state, AnomalyType.HIT_OUTSIDE_VIEW, String.format(Locale.ROOT,
                        "angle=%.0f deg distance=%.2f", angle, distance));
            }
        }
    }
}