package pl.code321.playercheatsstats.detection;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;

public class AimAnalyzer {
    private final DetectionEngine engine;

    AimAnalyzer(DetectionEngine engine) {
        this.engine = engine;
    }

    public void rotate(Player player, Location from, Location to) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.AIM) || player.isInsideVehicle()) return;
        float yaw = Stats.yawDelta(from.getYaw(), to.getYaw());
        if (yaw == 0) return;
        long now = System.currentTimeMillis();
        // Only camera movement around a fight is analysed.
        if (now - state.lastAttack > 3000) return;
        if (Math.abs(yaw) > 60) state.lastSnap = now;
        PlayerState.push(state.yawSteps, yaw, 40);
        if (state.yawSteps.size() == 40) {
            int identical = Stats.identicalSteps(state.yawSteps);
            if (identical >= 14) {
                engine.flag(player, state, AnomalyType.AIM_CONSTANT_STEP, "Powtarzalne ruchy kamery: " + identical + " z 40 kroków miało niemal identyczną wartość");
                state.yawSteps.clear();
            }
        }
    }

    void attack(Player player, PlayerState state, Entity target, long now) {
        if (!engine.enabled(Category.AIM)) return;
        state.observe(Category.AIM);
        if (now - state.lastSnap < 75) {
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
            if (state.lockedHits >= 15) {
                engine.flag(player, state, AnomalyType.AIM_LOCK,
                        String.format(Locale.ROOT, "15 trafień w poruszające się cele przy błędzie celowania poniżej %.1f°", 1.5));
                state.lockedHits = 0;
            }
        }
    }
}