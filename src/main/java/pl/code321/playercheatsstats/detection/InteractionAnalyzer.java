package pl.code321.playercheatsstats.detection;

import com.cryptomorin.xseries.XAttribute;
import org.bukkit.block.Block;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pl.code321.playercheatsstats.ai.AIAnalyzer;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;
import pl.code321.playercheatsstats.anticheat.detectors.FarInteractionCheck;
import pl.code321.playercheatsstats.anticheat.detectors.InteractionRateCheck;
import pl.code321.playercheatsstats.anticheat.detectors.PlaceRateCheck;
import pl.code321.playercheatsstats.anticheat.detectors.InventoryRateCheck;
import pl.code321.playercheatsstats.anticheat.detectors.FastTotemCheck;

public class InteractionAnalyzer {
    private final DetectionEngine engine;
    private final int maxPlaces;
    private final int maxCrystalUses;
    private final int maxAnchorUses;
    private final double rangeTolerance;
    private final long totemReplaceWindowMs;

    InteractionAnalyzer(DetectionEngine engine, ConfigurationManager config) {
        this.engine = engine;
        this.maxPlaces = (int) config.threshold("max-places-per-second", 14);
        this.maxCrystalUses = Math.max(3, (int) config.threshold("max-crystal-uses-per-2s", 8));
        this.maxAnchorUses = Math.max(3, (int) config.threshold("max-anchor-uses-per-2s", 8));
        this.rangeTolerance = Math.max(0.1, Math.min(1.0, config.threshold("interaction-range-tolerance", 0.75)));
        this.totemReplaceWindowMs = Math.max(250L, Math.min(3000L,
                (long) config.threshold("totem-replace-window-ms", 1500)));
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
        if (PlaceRateCheck.detect(state.places.size(), 2, maxPlaces)) {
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
            if (InteractionRateCheck.detect(state.interactIntervals.size(), Stats.variation(state.interactIntervals), 20, 160)) {
                engine.flag(player, state, AnomalyType.REGULAR_INTERACTION, "40 niemal równych odstępów między interakcjami, każdy krótszy niż 160 ms");
                state.interactIntervals.clear();
            }
        }
        if (block == null) return;
        double range = XAttribute.of("block_interaction_range").map(XAttribute::get).map(player::getAttribute)
                .map(a -> a.getValue()).orElse(4.5);
        var eye = player.getEyeLocation().toVector();
        var box = block.getBoundingBox();
        double distance = Stats.distanceToBox(eye.getX(), eye.getY(), eye.getZ(),
                box.getMinX(), box.getMinY(), box.getMinZ(),
                box.getMaxX(), box.getMaxY(), box.getMaxZ());
        // Measure to the nearest point of the block's collision box, not its centre.
        // Keep latency tolerance bounded; the old fixed +1.8 blocks hid meaningful excess reach.
        double allowed = range + Math.min(rangeTolerance, 0.15 + Math.max(0, player.getPing()) / 500.0);
        if (FarInteractionCheck.detect(distance, allowed)) {
            engine.flag(player, state, AnomalyType.FAR_INTERACTION, String.format(Locale.ROOT,
                    "Odległość do najbliższego punktu bloku: %.2f; dozwolony zasięg z tolerancją: %.2f; ping: %d ms; blok: %s", distance, allowed, player.getPing(), block.getType()));
        }
    }

    /** Records only repeated crystal-placement attempts on valid vanilla base blocks. */
    public void crystalUse(Player player) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.COMBAT)) return;
        state.observe(Category.COMBAT);
        long now = System.currentTimeMillis();
        engine.recordAiEvent(player, AIAnalyzer.EventType.CRYSTAL_USE, now);
        state.crystalUses.addLast(now);
        PlayerState.trim(state.crystalUses, now, 2000);
        if (state.crystalUses.size() >= maxCrystalUses) {
            engine.flag(player, state, AnomalyType.CRYSTAL_USE_BURST,
                    "Wykryto " + state.crystalUses.size() + " prób użycia kryształu w 2 s; sygnał automatyzacji, nie dowód AutoCrystal");
            state.crystalUses.clear();
        }
    }

    /** Tracks rapid respawn-anchor interactions; charging/detonating itself remains legal gameplay. */
    public void anchorUse(Player player) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.COMBAT)) return;
        state.observe(Category.COMBAT);
        long now = System.currentTimeMillis();
        engine.recordAiEvent(player, AIAnalyzer.EventType.ANCHOR_USE, now);
        state.anchorUses.addLast(now);
        PlayerState.trim(state.anchorUses, now, 2000);
        if (state.anchorUses.size() >= maxAnchorUses) {
            engine.flag(player, state, AnomalyType.ANCHOR_USE_BURST,
                    "Wykryto " + state.anchorUses.size() + " interakcji z kotwicą odrodzenia w 2 s; sygnał automatyzacji, nie dowód AutoAnchor");
            state.anchorUses.clear();
        }
    }

    /** Repeated totem pops are a weak combat signal; Bukkit cannot prove automatic offhand replacement. */
    public void totemPop(Player player) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.COMBAT)) return;
        state.observe(Category.COMBAT);
        long now = System.currentTimeMillis();
        engine.recordAiEvent(player, AIAnalyzer.EventType.TOTEM_POP, now);
        state.lastTotemPopAt = now;
        state.totemPops.addLast(now);
        PlayerState.trim(state.totemPops, now, 30_000);
        if (state.totemPops.size() >= 3) {
            engine.flag(player, state, AnomalyType.TOTEM_BURST,
                    "3 lub więcej aktywacji totemu w 30 s; może wynikać z intensywnej walki, AutoTotem nie jest potwierdzony");
            state.totemPops.clear();
        }
    }

    /**
     * Detects a fast server-visible offhand totem replacement after a pop.
     * This is a timing signal only: a manual hotkey swap can produce the same event.
     */
    public void totemSwap(Player player, Material itemMovedToOffhand) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.COMBAT)
                || itemMovedToOffhand != Material.TOTEM_OF_UNDYING) return;
        long now = System.currentTimeMillis();
        engine.recordAiEvent(player, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED, now);
        if (!isFastTotemReplacement(now, state.lastTotemPopAt, totemReplaceWindowMs)
                || !FastTotemCheck.detect(now - state.lastTotemPopAt, (int) totemReplaceWindowMs)) return;

        long elapsed = now - state.lastTotemPopAt;
        state.lastTotemPopAt = 0;
        state.fastTotemReplacements.addLast(now);
        PlayerState.trim(state.fastTotemReplacements, now, 60_000);
        if (state.fastTotemReplacements.size() >= 2) {
            engine.flag(player, state, AnomalyType.TOTEM_REPLACE_FAST,
                    "Co najmniej 2 razy zastąpiono totem w drugiej ręce w czasie do "
                            + totemReplaceWindowMs + " ms po aktywacji; ostatni czas: "
                            + elapsed + " ms; może to być ręczna szybka zamiana, nie dowód AutoTotem");
            state.fastTotemReplacements.clear();
        }
    }

    static boolean isFastTotemReplacement(long now, long lastPop, long windowMs) {
        long elapsed = now - lastPop;
        return lastPop > 0 && elapsed >= 0 && elapsed <= windowMs;
    }

    public boolean inventoryClick(Player player) {
        PlayerState state = engine.state(player);
        if (state == null || !engine.enabled(Category.INTERACTION)) return false;
        state.observe(Category.INTERACTION);
        long now = System.currentTimeMillis();
        state.clicks.addLast(now);
        PlayerState.trim(state.clicks, now, 2000);
        if (InventoryRateCheck.detect(state.clicks.size(), 2, 25)) {
            engine.flag(player, state, AnomalyType.FAST_INVENTORY, "Wykonano " + state.clicks.size() + " kliknięć w ekwipunku w ciągu 2 sekund");
            state.clicks.clear();
            return true;
        }
        return false;
    }
}