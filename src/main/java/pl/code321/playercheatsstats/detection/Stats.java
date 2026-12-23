package pl.code321.playercheatsstats.detection;

import java.util.Collection;

public final class Stats {
    private Stats() {
    }

    /** Standard deviation divided by mean; 1 when there is too little data to call anything regular. */
    public static double variation(Collection<? extends Number> values) {
        if (values.size() < 2) return 1;
        double mean = values.stream().mapToDouble(Number::doubleValue).average().orElse(0);
        if (mean == 0) return 1;
        double variance = values.stream().mapToDouble(v -> Math.pow(v.doubleValue() - mean, 2)).sum()
                / (values.size() - 1);
        return Math.sqrt(variance) / Math.abs(mean);
    }

    /** Largest number of nearly identical non-trivial rotation steps in the sample. */
    public static int identicalSteps(Collection<Float> steps) {
        int best = 0;
        for (float a : steps) {
            if (Math.abs(a) < 2f) continue;
            int count = 0;
            for (float b : steps) if (Math.abs(a - b) < 0.001f) count++;
            best = Math.max(best, count);
        }
        return best;
    }

    /** Euclidean distance from a point to the nearest point on an axis-aligned box. */
    public static double distanceToBox(double px, double py, double pz,
                                       double minX, double minY, double minZ,
                                       double maxX, double maxY, double maxZ) {
        double dx = Math.max(minX - px, Math.max(0, px - maxX));
        double dy = Math.max(minY - py, Math.max(0, py - maxY));
        double dz = Math.max(minZ - pz, Math.max(0, pz - maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Pitch is bounded by the game camera; a direct delta preserves vertical-only rotations. */
    public static float pitchDelta(float from, float to) {
        return to - from;
    }

    public static float yawDelta(float from, float to) {
        float delta = (to - from) % 360f;
        if (delta > 180f) delta -= 360f;
        if (delta < -180f) delta += 360f;
        return delta;
    }
}