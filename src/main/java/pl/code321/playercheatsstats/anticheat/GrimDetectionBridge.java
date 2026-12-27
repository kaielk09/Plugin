package pl.code321.playercheatsstats.anticheat;

import ac.grim.grimac.GrimAPI;
import ac.grim.grimac.api.AbstractCheck;
import ac.grim.grimac.api.GrimUser;
import ac.grim.grimac.api.event.events.FlagEvent;
import ac.grim.grimac.api.plugin.GrimPlugin;
import pl.code321.playercheatsstats.detection.DetectionEngine;

import java.util.Objects;
import java.util.function.Supplier;

/** Routes every native Grim flag into the PlayerCHEATSStats evidence pipeline. */
public final class GrimDetectionBridge {
    private final DetectionEngine engine;
    private final GrimPlugin owner;
    private boolean started;

    public GrimDetectionBridge(DetectionEngine engine) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.owner = GrimAPI.INSTANCE.getGrimPlugin();
    }

    public synchronized void start() {
        if (started) return;
        GrimAPI.INSTANCE.getEventBus().get(FlagEvent.class)
                .onFlagSupplier(owner, this::onFlag);
        started = true;
    }

    public synchronized void stop() {
        if (!started) return;
        GrimAPI.INSTANCE.getEventBus().unregisterAllListeners(owner);
        started = false;
    }

    private boolean onFlag(GrimUser user, AbstractCheck check,
                           Supplier<String> verbose, boolean currentlyCancelled) {
        if (!currentlyCancelled) {
            String detail;
            try {
                detail = verbose == null ? "" : Objects.toString(verbose.get(), "");
            } catch (RuntimeException ignored) {
                detail = "";
            }
            engine.recordGrimFlag(
                    user.getUniqueId(),
                    check.getCheckName(),
                    check.getStableKey(),
                    check.isExperimental(),
                    check.getViolations() + 1.0,
                    check.getSetbackVL(),
                    detail
            );
        }
        // Observational only: never cancel or suppress Grim's native check event.
        return currentlyCancelled;
    }
}
