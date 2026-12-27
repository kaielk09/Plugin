package ac.grim.grimac.manager;

import ac.grim.grimac.api.config.ConfigManager;
import ac.grim.grimac.api.config.ConfigReloadable;

/**
 * No-op punishment adapter for the embedded detection-only Grim engine.
 * Check enablement, violation levels and setback thresholds remain controlled
 * by Grim's normal per-check configuration and Check implementation.
 * All automatic bans are owned by PlayerCHEATSStats AnticheatManager.
 */
public final class PunishmentManager implements ConfigReloadable {
    public PunishmentManager(ac.grim.grimac.player.GrimPlayer ignored) {
        // Keep GrimPlayer's expected adapter contract without owning enforcement.
    }

    @Override
    public void reload(ConfigManager config) {
        // Intentionally empty: never enable/disable checks or apply punishments here.
    }

    public boolean handleAlert(ac.grim.grimac.player.GrimPlayer player, String verbose,
                               ac.grim.grimac.checks.Check check) {
        return false;
    }

    public boolean handleAlert(ac.grim.grimac.player.GrimPlayer player,
                               java.util.function.Supplier<String> verbose,
                               ac.grim.grimac.checks.Check check) {
        return false;
    }

    public void handleViolation(ac.grim.grimac.checks.Check check) {
        // Punishment counters belong exclusively to PlayerCHEATSStats.
    }
}
