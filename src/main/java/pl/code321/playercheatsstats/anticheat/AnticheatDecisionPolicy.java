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
 * Deterministic punishment gate.
 *
 * Ordinary gameplay heuristics must never bypass aggregate evidence requirements.
 * Only structurally impossible movement/rotation values cancelled at the packet
 * boundary can use the protocol-violation fast path, and that path still requires
 * repeated, high-quality evidence separated in time.
 */
public final class AnticheatDecisionPolicy {
    private static final long MIN_DISTINCT_PROTOCOL_SEPARATION_MS = 1_000L;
    private static final long MIN_REPEATED_PROTOCOL_SPAN_MS = 10_000L;
    private static final double MIN_PROTOCOL_QUALITY = 0.90;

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

        // Never let movement/combat heuristics such as hover, ascent, reach, or
        // multi-target observations directly issue a ban. They are probabilistic.
        if (protocolViolationsQualify(recent) || grimSetbackQualifies(recent)) return true;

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

    /**
     * Grim already applies its own setback VL to a check. Once a non-experimental
     * check crosses that configured threshold, the flag is strong enough for an
     * immediate PCS ban when automatic enforcement is ON. Below that threshold,
     * normal aggregate evidence rules still apply.
     */
    private static boolean grimSetbackQualifies(List<Evidence> recent) {
        return recent.stream().anyMatch(item ->
                item.type().name().startsWith("GRIM_") && item.quality() >= 0.95);
    }

    private static boolean protocolViolationsQualify(List<Evidence> recent) {
        List<Evidence> hard = recent.stream()
                .filter(AnticheatDecisionPolicy::isProtocolViolation)
                .filter(item -> item.quality() >= MIN_PROTOCOL_QUALITY)
                .toList();
        if (hard.size() < 2) return false;

        // Two different impossible packet classes, separated in time, provide
        // independent protocol evidence. Same-tick paired events are not enough.
        for (int i = 0; i < hard.size(); i++) {
            for (int j = i + 1; j < hard.size(); j++) {
                Evidence first = hard.get(i);
                Evidence second = hard.get(j);
                if (first.type() != second.type()
                        && Math.abs(first.time() - second.time()) >= MIN_DISTINCT_PROTOCOL_SEPARATION_MS) {
                    return true;
                }
            }
        }

        // Repeated reports of one malformed packet class must span at least ten
        // seconds. This prevents a short burst or a duplicated callback from
        // becoming an automatic punishment.
        if (hard.size() < 3) return false;
        long earliest = hard.stream().mapToLong(Evidence::time).min().orElse(0L);
        long latest = hard.stream().mapToLong(Evidence::time).max().orElse(0L);
        return latest - earliest >= MIN_REPEATED_PROTOCOL_SPAN_MS;
    }

    private static boolean isProtocolViolation(Evidence evidence) {
        return evidence.type() == AnomalyType.INVALID_MOVEMENT_PACKET
                || evidence.type() == AnomalyType.INVALID_ROTATION_PACKET;
    }
}
