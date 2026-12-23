package pl.code321.playercheatsstats.detection;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.Locale;

public class MiningAnalyzer {
    private static final BlockFace[] FACES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
            BlockFace.EAST, BlockFace.WEST};

    private final DetectionEngine engine;

    MiningAnalyzer(DetectionEngine engine) {
        this.engine = engine;
    }

    public void startDig(Player player, Block block) {
        PlayerState state = engine.state(player);
        if (state == null) return;
        float speed = block.getBreakSpeed(player);
        state.digBlock = block.getLocation();
        state.digStart = System.currentTimeMillis();
        state.digTicks = speed > 0 && speed < 1 ? (int) Math.ceil(1 / speed) : 0;
    }

    public void stopDig(Player player) {
        PlayerState state = engine.state(player);
        if (state != null) state.digBlock = null;
    }

    public void breakBlock(Player player, Block block) {
        PlayerState state = engine.state(player);
        if (state == null) return;
        state.minuteBreaks++;
        boolean matching = state.digBlock != null && state.digBlock.equals(block.getLocation());
        state.digBlock = null;
        if (player.getGameMode() != GameMode.SURVIVAL || !engine.enabled(Category.MINING)) return;
        state.observe(Category.MINING);

        if (matching && state.digTicks >= 8) {
            long taken = System.currentTimeMillis() - state.digStart;
            long expected = state.digTicks * 50L;
            // Effects or tool changes during digging speed it up, so require less than half the expected time.
            if (taken + player.getPing() < expected / 2 && block.getBreakSpeed(player) < 1) {
                engine.flag(player, state, AnomalyType.FAST_BREAK, String.format(Locale.ROOT,
                        "Blok: %s; czas zniszczenia: %d ms; szacowany czas minimalny: %d ms", block.getType(), taken, expected));
            }
        }

        String type = block.getType().name();
        if (block.getY() > 50 && !type.equals("ANCIENT_DEBRIS")) return;
        if (type.equals("STONE") || type.equals("DEEPSLATE") || type.equals("NETHERRACK") || type.equals("TUFF")) {
            state.minedStone++;
        } else if ((type.endsWith("DIAMOND_ORE") || type.equals("ANCIENT_DEBRIS")) && hidden(block)) {
            state.hiddenOres++;
        }
        if (state.minedStone >= 300) {
            double ratio = state.hiddenOres / (double) state.minedStone;
            if (ratio > 0.08) {
                engine.flag(player, state, AnomalyType.HIDDEN_ORE_RATIO, String.format(Locale.ROOT,
                        "Ukryte rudy: %d na %d wykopanych bloków (%.1f%%)", state.hiddenOres, state.minedStone, ratio * 100));
            }
            state.minedStone = 0;
            state.hiddenOres = 0;
        }
    }

    private static boolean hidden(Block block) {
        for (BlockFace face : FACES) {
            Block side = block.getRelative(face);
            // A neighbouring ore already dug from the same vein counts as visible.
            if (side.isPassable() || side.isLiquid()) return false;
        }
        return true;
    }
}