package pl.code321.playercheatsstats.detection;

import com.cryptomorin.xseries.XAttribute;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.AttackRange;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;
import pl.code321.playercheatsstats.anticheat.detectors.AttackRateCheck;
import pl.code321.playercheatsstats.anticheat.detectors.AttackIntervalCheck;
import pl.code321.playercheatsstats.anticheat.detectors.MultiTargetCheck;
import pl.code321.playercheatsstats.anticheat.detectors.ReachCheck;
import pl.code321.playercheatsstats.anticheat.detectors.OccludedHitCheck;

public class CombatAnalyzer {
    private final DetectionEngine engine;
    private final int maxCps;
    private final double reachTolerance;
    private final double extremeReachMargin;

    CombatAnalyzer(DetectionEngine engine, ConfigurationManager config) {
        this.engine = engine;
        this.maxCps = (int) config.threshold("max-clicks-per-second", 20);
        this.reachTolerance = Math.min(0.35, config.threshold("reach-tolerance", 0.35));
        this.extremeReachMargin = Math.max(0.5, config.threshold("extreme-reach-margin", 1.0));
    }

    public void swing(Player player) {
        PlayerState state = engine.state(player);
        // Arm swings while digging are not clicks on targets.
        if (state == null || !engine.enabled(Category.COMBAT) || state.digBlock != null) return;
        long now = System.currentTimeMillis();
        state.swings.addLast(now);
        PlayerState.trim(state.swings, now, 3000);
        if (AttackRateCheck.detect(state.swings.size(), 3, maxCps) && now - state.lastAttack < 3000) {
            engine.flag(player, state, AnomalyType.HIGH_ATTACK_RATE,
                    "Wykryto " + state.swings.size() + " kliknięć ataku w ciągu 3 sekund");
            state.blockAttacksUntil = now + 1000L;
            state.swings.clear();
        }
    }

    public boolean attack(Player player, Entity target) {
        PlayerState state = engine.state(player);
        if (state == null) return false;
        long now = System.currentTimeMillis();
        if (now < state.blockAttacksUntil) return true;
        state.minuteAttacks++;
        engine.aim().attack(player, state, target, now);
        if (!engine.enabled(Category.COMBAT)) return false;
        state.observe(Category.COMBAT);

        long interval = now - state.lastAttack;
        state.lastAttack = now;
        if (interval > 40 && interval < 1000) {
            PlayerState.push(state.attackIntervals, interval, 30);
            if (AttackIntervalCheck.detect(state.attackIntervals.size(), Stats.variation(state.attackIntervals), 30, 0.035)) {
                engine.flag(player, state, AnomalyType.REGULAR_ATTACKS, String.format(Locale.ROOT,
                        "30 odstępów między atakami; współczynnik zmienności: %.3f", Stats.variation(state.attackIntervals)));
                state.attackIntervals.clear();
            }
        }

        // Sweeping Edge can legitimately damage several mobs in one tick; only count PvP targets here.
        if (target instanceof Player) {
            PlayerState.trim(state.recentHits, now, 100);
            if (state.recentHits.isEmpty()) state.recentTargets.clear();
            state.recentHits.addLast(now);
            state.recentTargets.add(target.getUniqueId());
            if (MultiTargetCheck.detect(state.recentTargets.size(), 3)) {
                engine.flag(player, state, AnomalyType.MULTI_TARGET,
                        "Trafienia w " + state.recentTargets.size() + " różnych graczy w czasie krótszym niż 100 ms");
                state.recentTargets.clear();
                state.blockAttacksUntil = now + 1000L;
                return true;
            }
        }

        if (player.getGameMode() == GameMode.CREATIVE) return false;
        Vector eye = player.getEyeLocation().toVector();
        BoundingBox box = target.getBoundingBox();
        Vector closest = new Vector(
                Math.max(box.getMinX(), Math.min(eye.getX(), box.getMaxX())),
                Math.max(box.getMinY(), Math.min(eye.getY(), box.getMaxY())),
                Math.max(box.getMinZ(), Math.min(eye.getZ(), box.getMaxZ())));
        double distance = eye.distance(closest);

        // 1.21.11 allows an item to override the normal melee reach with minecraft:attack_range.
        // Respect that server-defined value so custom datapack weapons are not falsely flagged.
        double range = XAttribute.of("entity_interaction_range").map(XAttribute::get).map(player::getAttribute)
                .map(a -> a.getValue()).orElse(3.0);
        AttackRange itemRange = player.getInventory().getItemInMainHand().getData(DataComponentTypes.ATTACK_RANGE);
        if (itemRange != null) range = itemRange.maxReach();

        // Latency lets a moving target be further away on the server than on the attacker's screen.
        double allowed = range + reachTolerance + Math.min(0.5, player.getPing() / 500.0)
                + Math.min(0.5, target.getVelocity().length());
        if (ReachCheck.detect(distance, allowed + extremeReachMargin)) {
            // A single hit far beyond even the latency/motion allowance is a critical signal.
            state.reachHits.clear();
            state.reachTarget = null;
            engine.flag(player, state, AnomalyType.REACH, String.format(Locale.ROOT,
                    "[EXTREME_REACH] Jedno trafienie z %.2f bloku; dozwolony zasięg z tolerancją: %.2f bloku; "
                            + "przekroczenie: %.2f bloku; ping: %d ms; przedmiot: %s",
                    distance, allowed, distance - allowed, player.getPing(),
                    player.getInventory().getItemInMainHand().getType()));
            return true;
        } else if (ReachCheck.detect(distance, allowed)) {
            if (!target.getUniqueId().equals(state.reachTarget)) {
                state.reachHits.clear();
                state.reachTarget = target.getUniqueId();
            }
            state.reachHits.addLast(now);
            PlayerState.trim(state.reachHits, now, 15_000);
            if (state.reachHits.size() >= 2) {
                engine.flag(player, state, AnomalyType.REACH, String.format(Locale.ROOT,
                        "Odległość od celu: %.2f bloku; dozwolony zasięg: %.2f bloku; ping: %d ms; "
                                + "2 trafienia w tego samego celu poza zasięgiem w 15 s",
                        distance, allowed, player.getPing()));
                state.reachHits.clear();
                state.reachTarget = null;
                return true;
            }
        } else if (target.getUniqueId().equals(state.reachTarget)) {
            state.reachHits.clear();
            state.reachTarget = null;
        }

        // A successful damage event while the target is still fully occluded is a strong
        // but latency-sensitive signal. Require repeated hits on the same target.
        if (player.hasLineOfSight(target)) {
            if (target.getUniqueId().equals(state.occludedTarget)) {
                state.occludedHits.clear();
                state.occludedTarget = null;
            }
        } else {
            if (!target.getUniqueId().equals(state.occludedTarget)) {
                state.occludedHits.clear();
                state.occludedTarget = target.getUniqueId();
            }
            state.occludedHits.addLast(now);
            PlayerState.trim(state.occludedHits, now, 5000);
            if (OccludedHitCheck.detect(state.occludedHits.size(), 2)) {
                engine.flag(player, state, AnomalyType.OCCLUDED_HIT,
                        "Co najmniej 2 zarejestrowane trafienia w tego samego celu bez linii widzenia w 5 s; sprawdź ping i geometrię bloków");
                state.occludedHits.clear();
                state.occludedTarget = null;
                return true;
            }
        }

        Vector toCenter = box.getCenter().subtract(eye);
        if (distance > 1.5 && toCenter.lengthSquared() > 0) {
            double angle = Math.toDegrees(player.getEyeLocation().getDirection().angle(toCenter));
            if (angle > 100) {
                engine.flag(player, state, AnomalyType.HIT_OUTSIDE_VIEW, String.format(Locale.ROOT,
                        "Kąt między kierunkiem patrzenia a celem: %.0f°; odległość: %.2f bloku", angle, distance));
            }
        }
        return false;
    }
}