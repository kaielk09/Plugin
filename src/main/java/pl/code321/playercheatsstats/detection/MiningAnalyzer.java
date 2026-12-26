package pl.code321.playercheatsstats.detection;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;
import pl.code321.playercheatsstats.anticheat.detectors.FastBreakCheck;
import pl.code321.playercheatsstats.anticheat.detectors.HiddenOreCheck;

public class MiningAnalyzer {
    private static final BlockFace[] FACES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
            BlockFace.EAST, BlockFace.WEST};

    private final DetectionEngine engine;

    MiningAnalyzer(DetectionEngine engine) {
        this.engine = engine;
    }

    public void startDig(Player player, Block block, boolean instaBreak) {
        PlayerState state = engine.state(player);
        if (state == null) return;
        float speed = block.getBreakSpeed(player);
        state.digBlock = block.getLocation();
        state.digStart = System.currentTimeMillis();
        state.digTicks = speed > 0 && speed < 1 ? (int) Math.ceil(1.0 / speed) : 0;
        state.digInstant = instaBreak || speed >= 1.0f;
        state.digMaterial = block.getType().name();
    }

    public void stopDig(Player player) {
        PlayerState state = engine.state(player);
        if (state != null) {
            state.digBlock = null;
            state.digTicks = 0;
            state.digInstant = false;
            state.digMaterial = null;
        }
    }

    public boolean breakBlock(Player player, Block block) {
        PlayerState state = engine.state(player);
        if (state == null) return false;
        state.minuteBreaks++;
        boolean matching = state.digBlock != null && state.digBlock.equals(block.getLocation());
        int expectedTicks = state.digTicks;
        boolean instant = state.digInstant;
        String material = state.digMaterial == null ? block.getType().name() : state.digMaterial;
        long started = state.digStart;
        state.digBlock = null;
        state.digTicks = 0;
        state.digInstant = false;
        state.digMaterial = null;

        if (player.getGameMode() != GameMode.SURVIVAL || !engine.enabled(Category.MINING)) return false;
        state.observe(Category.MINING);

        boolean blockBreak = false;
        if (matching && !instant && expectedTicks >= 8) {
            long taken = Math.max(0, System.currentTimeMillis() - started);
            long expected = expectedTicks * 50L;
            long pingTolerance = Math.min(100, Math.max(0, player.getPing()) / 4L);
            long threshold = (long) (expected * 0.5) + pingTolerance;
            if (FastBreakCheck.detect(taken, expected, player.getPing())) {
                boolean extreme = isExtremeFastBreak(expectedTicks, taken, player.getPing());
                String prefix = extreme ? "[EXTREME_FAST_BREAK] " : "";
                engine.flag(player, state, AnomalyType.FAST_BREAK, String.format(Locale.ROOT,
                        "%sBlok: %s; czas zniszczenia: %d ms; oszacowany czas z serwerowego break speed: %d ms; ping: %d ms; próg: %d ms",
                        prefix, material, taken, expected, player.getPing(), threshold));
                // Only cancel the extreme, near-instant case; weaker timing anomalies remain evidence.
                blockBreak = extreme;
            }
        }

        String type = block.getType().name();
        if (block.getY() > 50 && !type.equals("ANCIENT_DEBRIS")) return blockBreak;
        if (type.equals("STONE") || type.equals("DEEPSLATE") || type.equals("NETHERRACK") || type.equals("TUFF")) {
            state.minedStone++;
        } else if ((type.endsWith("DIAMOND_ORE") || type.equals("ANCIENT_DEBRIS")) && hidden(block)) {
            state.hiddenOres++;
        }
        if (state.minedStone >= 300) {
            double ratio = state.hiddenOres / (double) state.minedStone;
            if (HiddenOreCheck.detect(state.minedStone, state.hiddenOres, 0.08)) {
                engine.flag(player, state, AnomalyType.HIDDEN_ORE_RATIO, String.format(Locale.ROOT,
                        "Ukryte rudy: %d na %d wykopanych bloków (%.1f%%)", state.hiddenOres, state.minedStone, ratio * 100));
            }
            state.minedStone = 0;
            state.hiddenOres = 0;
        }
        return blockBreak;
    }

    static boolean isExtremeFastBreak(int expectedTicks, long elapsedMillis, int ping) {
        return expectedTicks >= 12 && elapsedMillis <= 50 && ping >= 0 && ping <= 120;
    }

    private static boolean hidden(Block block) {
        for (BlockFace face : FACES) {
            Block side = block.getRelative(face);
            if (side.isPassable() || side.isLiquid()) return false;
        }
        return true;
    }
}