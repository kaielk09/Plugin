package pl.code321.playercheatsstats.ai;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Combines distinct observed signal families into a bounded manual-review priority index. */
final class SignalFusion {
    private SignalFusion() {}

    static AIAnalyzer.Finding summarize(List<AIAnalyzer.Finding> findings) {
        Map<String, Integer> domains = new HashMap<>();
        for (AIAnalyzer.Finding finding : findings) {
            if (finding == null || finding.signalStrength() <= 0) continue;
            String domain = domain(finding.patternId());
            if (domain != null) domains.merge(domain, finding.signalStrength(), Math::max);
        }
        if (domains.isEmpty()) {
            return new AIAnalyzer.Finding("REVIEW_PRIORITY",
                    AIAnalyzer.PatternStatus.NO_PATTERN, 0, 0,
                    List.of("Brak dodatnich sygnałów w analizowanych danych.",
                            "To nie potwierdza, że gracz jest czysty; oznacza tylko brak wzorca w tym klipie."));
        }

        List<Integer> strengths = domains.values().stream()
                .sorted(Comparator.reverseOrder()).toList();
        double score = strengths.getFirst();
        for (int i = 1; i < strengths.size(); i++) score += strengths.get(i) * 0.25;
        int bounded = Math.min(75, (int) Math.round(score));
        AIAnalyzer.PatternStatus status = domains.size() >= 2
                ? AIAnalyzer.PatternStatus.REPEATED_SIGNAL : AIAnalyzer.PatternStatus.WEAK_SIGNAL;
        return new AIAnalyzer.Finding("REVIEW_PRIORITY", status, bounded, domains.size(),
                List.of("Sygnały z " + domains.size() + " odrębnych grup: " + String.join(", ", domains.keySet().stream().sorted().toList()) + ".",
                        "Indeks priorytetu ręcznej kontroli: " + bounded + "/100; nie jest to prawdopodobieństwo cheata ani dowód.",
                        "Powiązane sygnały mogą mieć wspólną przyczynę; administrator powinien sprawdzić klip i niezależne dowody."));
    }

    private static String domain(String id) {
        return switch (id) {
            case "AUTOTOTEM", "AUTOCRYSTAL", "AUTOANCHOR" -> "automatyzacja interakcji";
            case "AUTOCLICKER_TIMING", "INVENTORY_MACRO_TIMING" -> "regularność wejścia";
            case "MOVEMENT_SPEED_OUTLIER" -> "ruch";
            default -> null;
        };
    }
}
