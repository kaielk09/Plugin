package pl.code321.playercheatsstats.detection;

import pl.code321.playercheatsstats.model.Evidence;

import java.util.List;

/**
 * Heuristic confidence in the strength of an observed signal, not proof that
 * a player is cheating. Repeated independent observations raise confidence.
 */
public final class DetectionConfidence {
    private static final long CORROBORATION_WINDOW_MS = 30_000L;
    private static final int MAX_CORROBORATIONS = 5;

    private DetectionConfidence() { }

    public static int calculate(Evidence target, List<Evidence> all) {
        double quality = clamp(target.quality());
        double severity = clamp(target.severity());
        double weighted = quality * 0.70 + severity * 0.30;
        int confidence = 1 + (int) Math.round(weighted * 98.0);

        long corroborations = all.stream()
                .filter(other -> other != target)
                .filter(other -> other.type() == target.type())
                .filter(other -> Math.abs(target.time() - other.time()) <= CORROBORATION_WINDOW_MS)
                .count();
        confidence += Math.min(MAX_CORROBORATIONS, corroborations) * 2;

        if (target.context() != null && target.context().startsWith("[EXTREME_")) {
            return 100;
        }
        return Math.max(1, Math.min(99, confidence));
    }

    public static String band(int confidence) {
        int value = Math.max(1, Math.min(100, confidence));
        if (value >= 100) return "CONFIRMED_SIGNAL";
        if (value >= 90) return "VERY_HIGH";
        if (value >= 75) return "HIGH";
        if (value >= 50) return "MEDIUM";
        if (value >= 25) return "LOW";
        return "VERY_LOW";
    }

    private static double clamp(double value) {
        return Double.isFinite(value) ? Math.max(0.0, Math.min(1.0, value)) : 0.0;
    }
}
