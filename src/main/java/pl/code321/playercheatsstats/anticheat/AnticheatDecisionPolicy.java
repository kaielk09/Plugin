package pl.code321.playercheatsstats.anticheat;

import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.model.CategoryScore;
import pl.code321.playercheatsstats.model.Evidence;
import pl.code321.playercheatsstats.model.ProfileData;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic punishment gate. Repeated high-confidence violations can qualify
 * without waiting for hundreds of unrelated observations; weaker signals still
 * require corroboration from independent categories.
 */
public final class AnticheatDecisionPolicy {
    private AnticheatDecisionPolicy() {}

    public record Thresholds(int overallScore, int confidence, long minimumObservations,
                             int independentCategories, int categoryScore,
                             int evidencePerCategory, int distinctTypesPerCategory,
                             long recentWindowSeconds) {}

    public static boolean qualifies(ProfileData profile, Thresholds thresholds, long now) {
        if (profile == null || thresholds == null) return false;
        long cutoff = now - Math.max(60L, thresholds.recentWindowSeconds()) * 1000L;
        List<Evidence> recent = profile.evidence().stream()
                .filter(item -> item != null && item.time() >= cutoff && item.time() <= now)
                .toList();

        List<Evidence> critical = recent.stream().filter(AnticheatDecisionPolicy::isCritical).toList();
        long criticalTypes = critical.stream().map(Evidence::type).distinct().count();
        boolean independentCriticalChecks = false;
        for (int i = 0; i < critical.size() && !independentCriticalChecks; i++) {
            for (int j = i + 1; j < critical.size(); j++) {
                if (critical.get(i).type() != critical.get(j).type()
                        && Math.abs(critical.get(i).time() - critical.get(j).time()) >= 1_000L) {
                    independentCriticalChecks = true;
                    break;
                }
            }
        }
        // Two different critical checks must be separated in time; three repeats of one
        // critical type are also sufficient because each detector has its own cooldown.
        if (critical.size() >= 2 && (independentCriticalChecks || critical.size() >= 3)) return true;

        var score = profile.score();
        if (score.score() < thresholds.overallScore()
                || score.confidence() < thresholds.confidence()
                || score.observations() < thresholds.minimumObservations()) return false;

        Map<Category, Set<AnomalyType>> types = new EnumMap<>(Category.class);
        Map<Category, Integer> counts = new EnumMap<>(Category.class);
        for (Evidence item : recent) {
            counts.merge(item.category(), 1, Integer::sum);
            types.computeIfAbsent(item.category(), ignored -> EnumSet.noneOf(AnomalyType.class))
                    .add(item.type());
        }

        int qualifyingCategories = 0;
        for (CategoryScore category : score.categories().values()) {
            if (category.score() >= thresholds.categoryScore()
                    && counts.getOrDefault(category.category(), 0) >= thresholds.evidencePerCategory()
                    && types.getOrDefault(category.category(), Set.of()).size()
                    >= thresholds.distinctTypesPerCategory()) {
                qualifyingCategories++;
            }
        }
        return qualifyingCategories >= thresholds.independentCategories();
    }

    private static boolean isCritical(Evidence evidence) {
        return switch (evidence.type()) {
            case INVALID_MOVEMENT_PACKET, INVALID_ROTATION_PACKET,
                 HOVER, IMPOSSIBLE_ASCENT, OCCLUDED_HIT, MULTI_TARGET -> true;
            case REACH -> hasMarker(evidence, "[EXTREME_REACH]");
            case COBWEB_SPEED -> hasMarker(evidence, "[EXTREME_COBWEB]");
            case FAST_BREAK -> hasMarker(evidence, "[EXTREME_FAST_BREAK]");
            default -> false;
        };
    }

    private static boolean hasMarker(Evidence evidence, String marker) {
        return evidence.context() != null && evidence.context().startsWith(marker);
    }
}
