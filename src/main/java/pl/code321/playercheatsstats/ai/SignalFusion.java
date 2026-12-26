package pl.code321.playercheatsstats.ai;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fuses only independent, positive findings. Correlated signals share a domain
 * and cannot inflate the review priority merely by being emitted by several rules.
 */
final class SignalFusion {
    private SignalFusion() {}

    static AIAnalyzer.Finding summarize(List<AIAnalyzer.Finding> findings) {
        Map<String, Integer> domains = new HashMap<>();
        boolean repeatedWithinPattern = false;
        for (AIAnalyzer.Finding finding : findings) {
            if (finding == null || finding.signalStrength() <= 0) continue;
            if (finding.status() != AIAnalyzer.PatternStatus.WEAK_SIGNAL
                    && finding.status() != AIAnalyzer.PatternStatus.REPEATED_SIGNAL) continue;
            if (finding.status() == AIAnalyzer.PatternStatus.REPEATED_SIGNAL
                    && finding.signalStrength() >= 30) repeatedWithinPattern = true;
            String domain = domain(finding.patternId());
            if (domain != null) domains.merge(domain, finding.signalStrength(), Math::max);
        }
        if (domains.isEmpty()) {
            return new AIAnalyzer.Finding("REVIEW_PRIORITY",
                    AIAnalyzer.PatternStatus.NO_PATTERN, 0, 0,
                    List.of("Brak dodatnich sygnałów w analizowanych danych.",
                            "To nie potwierdza, że gracz jest czysty; oznacza tylko brak wzorca w tym klipie."));
        }

        int strongest = 0;
        int secondary = 0;
        int tertiary = 0;
        for (int strength : domains.values()) {
            if (strength > strongest) {
                tertiary = secondary;
                secondary = strongest;
                strongest = strength;
            } else if (strength > secondary) {
                tertiary = secondary;
                secondary = strength;
            } else if (strength > tertiary) {
                tertiary = strength;
            }
        }

        // Secondary independent domains contribute less; no raw signal is counted twice.
        int bounded = Math.min(75, (int) Math.round(strongest
                + secondary * 0.25 + tertiary * 0.10));
        boolean crossDomain = domains.size() >= 2 && bounded >= 30;
        AIAnalyzer.PatternStatus status = repeatedWithinPattern || crossDomain
                ? AIAnalyzer.PatternStatus.REPEATED_SIGNAL : AIAnalyzer.PatternStatus.WEAK_SIGNAL;
        return new AIAnalyzer.Finding("REVIEW_PRIORITY", status, bounded, domains.size(),
                List.of("Sygnały z " + domains.size() + " niezależnych grup: "
                                + String.join(", ", domains.keySet().stream().sorted().toList()) + ".",
                        "Indeks priorytetu ręcznej kontroli: " + bounded + "/100; nie jest to prawdopodobieństwo cheata ani dowód.",
                        "Powiązane zdarzenia są łączone w jedną grupę, aby nie zawyżać wyniku.",
                        "Administrator powinien sprawdzić klip, warunki serwera i niezależne dowody."));
    }

    private static String domain(String id) {
        return switch (id) {
            case "AUTOTOTEM", "AUTOCRYSTAL", "AUTOANCHOR", "FAST_INTERACTION" -> "automatyzacja interakcji";
            case "AUTOCLICKER_TIMING", "INVENTORY_MACRO_TIMING",
                 "FAST_MINING", "FAST_PLACE" -> "regularność i tempo działań";
            case "MOVEMENT_SPEED_OUTLIER" -> "ruch";
            default -> null;
        };
    }
}
