package ac.grim.grimac.manager;

import ac.grim.grimac.api.AbstractCheck;
import ac.grim.grimac.api.config.ConfigManager;
import ac.grim.grimac.api.config.ConfigReloadable;
import ac.grim.grimac.checks.Check;
import ac.grim.grimac.player.GrimPlayer;

/**
 * Detection-only adapter for PlayerCHEATSStats.
 *
 * Grim's upstream punishment groups, chat alerts, webhooks and console command
 * execution are deliberately disabled. Every normal check remains enabled and
 * its flags are forwarded through Grim's FlagEvent channel to the PCS panel.
 */
public class PunishmentManager implements ConfigReloadable {
    private final GrimPlayer player;

    public PunishmentManager(GrimPlayer player) {
        this.player = player;
    }

    @Override
    public void reload(ConfigManager config) {
        for (AbstractCheck check : player.getChecks()) {
            check.setEnabled(true);
        }
    }

    public boolean handleAlert(GrimPlayer player, String verbose, Check check) {
        return false;
    }

    public boolean handleAlert(GrimPlayer player, java.util.function.Supplier<String> verbose, Check check) {
        return false;
    }

    public void handleViolation(Check check) {
        // Punishment counters belong exclusively to PlayerCHEATSStats AntiCheat.
    }
}
