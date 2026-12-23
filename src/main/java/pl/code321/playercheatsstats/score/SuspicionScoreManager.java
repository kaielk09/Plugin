package pl.code321.playercheatsstats.score;

import pl.code321.playercheatsstats.model.*;

import java.util.*;

/** Deterministic scoring: the same evidence, observations and time always give the same result. */
public class SuspicionScoreManager {
    private static final double[] SECONDARY_WEIGHTS = {0.35, 0.20, 0.10, 0.05, 0.05};
    private static final double DAY = 86_400_000d;

    private final ScoreSettings settings;

    public SuspicionScoreManager(ScoreSettings settings) {
        this.settings = settings;
    }

    public CheatSuspicionScore calculate(List<Evidence> evidence, Map<Category, Long> observations, long now) {
        Map<Category, CategoryScore> categories = new EnumMap<>(Category.class);
        long totalObservations = 0;
        for (Category category : Category.values()) {
            List<Evidence> own = evidence.stream().filter(e -> e.category() == category).toList();
            long count = observations.getOrDefault(category, 0L);
            totalObservations += count;
            categories.put(category, new CategoryScore(category, categoryScore(own, now),
                    confidence(own, count), count, own.size()));
        }

        List<CategoryScore> sorted = categories.values().stream()
                .sorted(Comparator.comparingInt(CategoryScore::score).reversed()).toList();
        double overall = sorted.getFirst().score();
        for (int i = 1; i < sorted.size(); i++) {
            overall += (100 - overall) * SECONDARY_WEIGHTS[i - 1] * sorted.get(i).score() / 100.0;
        }

        // Confidence follows the categories that drive the score; with no anomalies it follows the data volume.
        double weighted = 0;
        double weights = 0;
        for (CategoryScore c : sorted) {
            weighted += c.confidence() * (double) c.score();
            weights += c.score();
        }
        int confidence = weights > 0 ? (int) Math.round(weighted / weights)
                : (int) Math.round(100 * dataConfidence(totalObservations));
        return new CheatSuspicionScore((int) Math.round(overall), confidence, totalObservations, now, categories);
    }

    public int categoryScore(List<Evidence> evidence, long now) {
        Map<AnomalyType, List<Double>> byType = new EnumMap<>(AnomalyType.class);
        Set<Long> seen = new HashSet<>();
        for (Evidence e : evidence) {
            if (e.id() > 0 && !seen.add(e.id())) continue;
            double age = Math.max(0, now - e.time()) / DAY;
            double decay = Math.pow(0.5, age / settings.halfLifeDays());

            // A server-confirmed single hit far beyond the effective 1.21.11 reach is a critical signal.
            // Keep the 99 score only while the evidence is recent and its measurement quality is adequate.
            if (e.type() == AnomalyType.REACH && e.context() != null
                    && e.context().startsWith("[EXTREME_REACH]")
                    && e.quality() * decay >= 0.50) {
                return 99;
            }

            double weight = e.severity() * e.quality() * decay;
            byType.computeIfAbsent(e.type(), k -> new ArrayList<>()).add(weight);
        }
        double raw = 0;
        for (List<Double> weights : byType.values()) {
            weights.sort(Comparator.reverseOrder());
            double factor = 1;
            for (double weight : weights) {
                raw += weight * factor;
                factor *= settings.repeatFactor();
            }
        }
        return (int) Math.round(100 * (1 - Math.exp(-raw / settings.saturation())));
    }

    private double dataConfidence(long observations) {
        return 1 - Math.exp(-observations / settings.confidenceObservations());
    }

    private int confidence(List<Evidence> evidence, long observations) {
        double quality = evidence.stream().mapToDouble(Evidence::quality).average().orElse(1);
        return (int) Math.round(100 * dataConfidence(observations) * (0.5 + 0.5 * quality));
    }

    /** How many points of the overall score disappear without this record. */
    public int impact(List<Evidence> all, Evidence target, long now) {
        List<Evidence> without = all.stream().filter(e -> e != target).toList();
        return Math.max(0, calculate(all, Map.of(), now).score() - calculate(without, Map.of(), now).score());
    }
}