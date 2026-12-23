package pl.code321.playercheatsstats.detection;

import com.cryptomorin.xseries.XAttribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;

public class InteractionAnalyzer {
    private final DetectionEngine engine;
    private final int maxPlaces;

    InteractionAnalyzer(DetectionEngine engine, ConfigurationManager config) {
        this.engine = engine;
        this.maxPlaces = (int) config.threshold("max-places-per-second", 14);
    }

    public void place(Player player) {
        PlayerState state = engine.state(player);
        if (state == null) return;
        state.minutePlaces++;
        if (!engine.enabled(Category.INTERACTION)) return;
        state.observe(Category.INTERACTION);
        long now = System.currentTimeMillis();
        state.places.addLast(now);
        PlayerState.trim(state.places, now, 2000);
        if (state.places.size() > maxPlaces * 2) {
            engine.flag(player, state, AnomalyType.PLACE_RATE, "Postawiono " + state.places.size() + " bloków w ciągu 2 sekund");
            state.places.clear();
        }
    }

    public void interact(Player player, Block block) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.INTERACTION)) return;
        state.observe(Category.INTERACTION);
        long now = System.currentTimeMillis();
        long interval = now - state.lastInteract;
        state.lastInteract = now;
        // Holding the button repeats every 200ms in vanilla, so only faster rhythms are considered.
        if (interval > 20 && interval < 160) {
            PlayerState.push(state.interactIntervals, interval, 40);
            if (state.interactIntervals.size() == 40 && Stats.variation(state.interactIntervals) < 0.03) {
                engine.flag(player, state, AnomalyType.REGULAR_INTERACTION, "40 niemal równych odstępów między interakcjami, każdy krótszy niż 160 ms");
                state.interactIntervals.clear();
            }
        }
        if (block == null) return;
        double range = XAttribute.of("block_interaction_range").map(XAttribute::get).map(player::getAttribute)
                .map(a -> a.getValue()).orElse(4.5);
        double distance = player.getEyeLocation().distance(block.getLocation().add(0.5, 0.5, 0.5));
        double allowed = range + 1.8 + Math.min(1.5, player.getPing() / 200.0);
        if (distance > allowed) {
            engine.flag(player, state, AnomalyType.FAR_INTERACTION, String.format(Locale.ROOT,
                    "Odległość od bloku: %.2f; dozwolony zasięg: %.2f; blok: %s", distance, allowed, block.getType()));
        }
    }

    public void inventoryClick(Player player) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.INTERACTION)) return;
        state.observe(Category.INTERACTION);
        long now = System.currentTimeMillis();
        state.clicks.addLast(now);
        PlayerState.trim(state.clicks, now, 2000);
        if (state.clicks.size() > 50) {
            engine.flag(player, state, AnomalyType.FAST_INVENTORY, "Wykonano " + state.clicks.size() + " kliknięć w ekwipunku w ciągu 2 sekund");
            state.clicks.clear();
        }
    }
}