package pl.code321.playercheatsstats.detection;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;
import pl.code321.playercheatsstats.anticheat.detectors.AimStepCheck;
import pl.code321.playercheatsstats.anticheat.detectors.AimSnapCheck;
import pl.code321.playercheatsstats.anticheat.detectors.AimLockCheck;

public class AimAnalyzer {
    private final DetectionEngine engine;

    AimAnalyzer(DetectionEngine engine) {
        this.engine = engine;
    }

    public void rotate(Player player, Location from, Location to) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.AIM) || player.isInsideVehicle()) return;
        float yaw = Stats.yawDelta(from.getYaw(), to.getYaw());
        float pitch = Stats.pitchDelta(from.getPitch(), to.getPitch());
        if (yaw == 0 && pitch == 0) return;
        long now = System.currentTimeMillis();
        // Only camera movement around a fight is analysed. Pitch-only aim changes
        // are important too; ignoring them misses vertical snap/step patterns.
        if (now - state.lastAttack > 3000) return;
        if (Math.abs(yaw) > 60 || Math.abs(pitch) > 35) state.lastSnap = now;

        if (yaw != 0) {
            PlayerState.push(state.yawSteps, yaw, 40);
            if (state.yawSteps.size() == 40) {
                int identical = Stats.identicalSteps(state.yawSteps);
                if (AimStepCheck.detect(identical, state.yawSteps.size(), 14)) {
                    engine.flag(player, state, AnomalyType.AIM_CONSTANT_STEP,
                            "Powtarzalne poziome ruchy kamery: " + identical + " z 40 kroków miało niemal identyczną wartość");
                    state.yawSteps.clear();
                }
            }
        }
        if (pitch != 0) {
            PlayerState.push(state.pitchSteps, pitch, 40);
            if (state.pitchSteps.size() == 40) {
                int identical = Stats.identicalSteps(state.pitchSteps);
                if (AimStepCheck.detect(identical, state.pitchSteps.size(), 14)) {
                    engine.flag(player, state, AnomalyType.AIM_CONSTANT_PITCH_STEP,
                            "Powtarzalne pionowe ruchy kamery: " + identical + " z 40 kroków miało niemal identyczną wartość");
                    state.pitchSteps.clear();
                }
            }
        }
    }

    void attack(Player player, PlayerState state, Entity target, long now) {
        if (!engine.enabled(Category.AIM)) return;
        state.observe(Category.AIM);
        if (AimSnapCheck.detect(61, now - state.lastSnap)) {
            state.snaps.addLast(now);
            PlayerState.trim(state.snaps, now, 60_000);
            if (state.snaps.size() >= 5) {
                engine.flag(player, state, AnomalyType.AIM_SNAP, "5 ataków nastąpiło bezpośrednio po gwałtownym obrocie kamery (>60°) w ciągu 60 sekund");
                state.snaps.clear();
            }
        }
        Vector toCenter = target.getBoundingBox().getCenter().subtract(player.getEyeLocation().toVector());
        boolean moving = target.getVelocity().setY(0).lengthSquared() > 0.01;
        if (moving && toCenter.lengthSquared() > 4) {
            double error = Math.toDegrees(player.getEyeLocation().getDirection().angle(toCenter));
            state.lockedHits = error < 1.5 ? state.lockedHits + 1 : 0;
            if (AimLockCheck.detect(error, state.lockedHits)) {
                engine.flag(player, state, AnomalyType.AIM_LOCK,
                        String.format(Locale.ROOT, "15 trafień w poruszające się cele przy błędzie celowania poniżej %.1f°", 1.5));
                state.lockedHits = 0;
            }
        }
    }
}