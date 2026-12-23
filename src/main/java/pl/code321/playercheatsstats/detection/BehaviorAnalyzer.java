package pl.code321.playercheatsstats.detection;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.baseline.BaselineManager;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;

public class BehaviorAnalyzer {
    private final JavaPlugin plugin;
    private final DetectionEngine engine;
    private final BaselineManager baselines;
    private final double zLimit;

    BehaviorAnalyzer(JavaPlugin plugin, DetectionEngine engine, ConfigurationManager config, BaselineManager baselines) {
        this.plugin = plugin;
        this.engine = engine;
        this.baselines = baselines;
        this.zLimit = config.threshold("baseline-z-score", 4);
    }

    void minute(Player player, PlayerState state) {
        if (engine.enabled(Category.BEHAVIOR)) {
            int actions = state.minuteAttacks + state.minuteBreaks + state.minutePlaces;
            boolean clean = !state.minuteDirty;
            compare(player, state, "attacks", state.minuteAttacks, clean);
            compare(player, state, "breaks", state.minuteBreaks, clean);
            compare(player, state, "places", state.minutePlaces, clean);
            compare(player, state, "distance", state.minuteDistance, clean);
            if (actions > 0 || state.minuteDistance > 0) state.observe(Category.BEHAVIOR);

            boolean repetitive = actions >= 30 && state.minuteViews.size() <= 1;
            state.repetitiveMinutes = repetitive ? state.repetitiveMinutes + 1 : 0;
            if (state.repetitiveMinutes >= 15) {
                engine.flag(player, state, AnomalyType.REPETITIVE_ACTIONS,
                        "Co najmniej 15 minut aktywności przy niemal niezmiennym kierunku patrzenia");
                state.repetitiveMinutes = 0;
            }
            var location = player.getLocation();
            state.minuteViews.clear();
            state.minuteViews.add(view(location.getYaw(), location.getPitch()));
        }
        state.minuteAttacks = 0;
        state.minuteBreaks = 0;
        state.minutePlaces = 0;
        state.minuteDistance = 0;
        state.minuteDirty = false;
    }

    static String view(float yaw, float pitch) {
        return Math.round(yaw) + ":" + Math.round(pitch);
    }

    private void compare(Player player, PlayerState state, String metric, double value, boolean clean) {
        if (value <= 0) return;
        baselines.observe(player.getUniqueId(), metric, value, clean, zLimit, System.currentTimeMillis())
                .thenAccept(z -> {
                    // Travel distance legitimately jumps with elytra or vehicles, so it is only recorded.
                    if (z < zLimit || metric.equals("distance") || !plugin.isEnabled()) return;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        // A delayed database result must not write into a state object from an old session.
                        if (player.isOnline() && engine.isCurrent(player, state)) {
                            String label = switch (metric) {
                                case "attacks" -> "ataki";
                                case "breaks" -> "zniszczone bloki";
                                case "places" -> "postawione bloki";
                                case "distance" -> "przebyty dystans";
                                default -> metric;
                            };
                            engine.flag(player, state, AnomalyType.BASELINE_DEVIATION, String.format(Locale.ROOT,
                                    "Nietypowa aktywność: %s = %.0f na minutę; odchylenie od własnej normy: %.1f", label, value, z));
                        }
                    });
                });
    }
}