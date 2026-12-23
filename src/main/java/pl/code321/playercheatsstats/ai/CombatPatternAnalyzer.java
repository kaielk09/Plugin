package pl.code321.playercheatsstats.ai;

import java.util.List;

/** Summarizes server-observed combat cadence without treating hits as proof of automation. */
final class CombatPatternAnalyzer {
    AIAnalyzer.Finding analyze(List<AIAnalyzer.Event> events) {
        if (events == null || events.isEmpty()) {
            return new AIAnalyzer.Finding("COMBAT_CONTEXT",
                    AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Klip nie zawiera zdarzeń walki."));
        }
        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        int attacks = 0;
        int swings = 0;
        for (AIAnalyzer.Event event : events) {
            if (event == null) continue;
            if (event.type() == AIAnalyzer.EventType.ENTITY_ATTACK
                    || event.type() == AIAnalyzer.EventType.PLAYER_SWING) {
                first = Math.min(first, event.timestampMillis());
                last = Math.max(last, event.timestampMillis());
            }
            if (event.type() == AIAnalyzer.EventType.ENTITY_ATTACK) attacks++;
            if (event.type() == AIAnalyzer.EventType.PLAYER_SWING) swings++;
        }
        if (attacks == 0 && swings == 0) {
            return new AIAnalyzer.Finding("COMBAT_CONTEXT",
                    AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Nie zarejestrowano ataków ani machnięć w klipie."));
        }
        long duration = first == Long.MAX_VALUE ? 0L : Math.max(0L, last - first);
        double rate = duration < 1_000L ? attacks : attacks * 1_000.0 / duration;
        return new AIAnalyzer.Finding("COMBAT_CONTEXT",
                AIAnalyzer.PatternStatus.NO_PATTERN, 0, attacks,
                List.of("Zdarzenia walki: trafienia/ataki " + attacks + ", machnięcia " + swings + ".",
                        String.format(java.util.Locale.ROOT,
                                "Tempo zarejestrowanych zdarzeń ataku: %.2f/s w oknie %d ms.", rate, duration),
                        "Liczba trafień zależy od celów, cooldownu, trybu gry i innych pluginów; sama nie określa sposobu sterowania."));
    }
}
