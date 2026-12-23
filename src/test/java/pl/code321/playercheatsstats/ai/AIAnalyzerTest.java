package pl.code321.playercheatsstats.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AIAnalyzerTest {
    private final AIAnalyzer analyzer = new AIAnalyzer();

    @Test
    void emptyInputIsInsufficientData() {
        var result = analyzer.analyze(List.of(), 10_000);
        assertEquals(AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, result.findings().getFirst().status());
    }

    @Test
    void oneFastReplacementIsOnlyAWeakSignal() {
        var events = List.of(
                new AIAnalyzer.Event(1_000, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(1_700, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED)
        );
        var finding = analyzer.analyze(events, 2_000).findings().getFirst();
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
        assertEquals(20, finding.signalStrength());
    }

    @Test
    void repeatedFastReplacementsRaiseSignalButDoNotClaimProof() {
        var events = List.of(
                new AIAnalyzer.Event(1_000, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(1_600, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED),
                new AIAnalyzer.Event(10_000, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(10_500, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED)
        );
        var finding = analyzer.analyze(events, 11_000).findings().getFirst();
        assertEquals(AIAnalyzer.PatternStatus.REPEATED_SIGNAL, finding.status());
        assertEquals(30, finding.signalStrength());
        assertTrue(finding.reasons().stream().anyMatch(reason -> reason.contains("nie stanowi dowodu")));
    }

    @Test
    void manualSwapIsNotCountedAsAutomation() {
        var events = List.of(
                new AIAnalyzer.Event(1_000, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(1_450, AIAnalyzer.EventType.MANUAL_OFFHAND_SWAP),
                new AIAnalyzer.Event(1_500, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED)
        );
        var finding = analyzer.analyze(events, 2_000).findings().getFirst();
        assertEquals(AIAnalyzer.PatternStatus.NO_PATTERN, finding.status());
        assertEquals(0, finding.signalStrength());
    }

    @Test
    void ignoresEventsOlderThanAnalysisWindow() {
        var events = List.of(
                new AIAnalyzer.Event(1_000, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(1_500, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED)
        );
        var finding = analyzer.analyze(events, 100_000).findings().getFirst();
        assertEquals(AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, finding.status());
    }

    @Test
    void capsInputToBoundedNumberOfEvents() {
        var events = new java.util.ArrayList<AIAnalyzer.Event>();
        for (int i = 0; i < AIAnalyzer.MAX_EVENTS + 20; i++) {
            events.add(new AIAnalyzer.Event(i, AIAnalyzer.EventType.INVENTORY_ACTION));
        }
        var result = analyzer.analyze(events, AIAnalyzer.MAX_EVENTS + 30L);
        assertTrue(result.truncated());
        assertTrue(result.eventsAnalyzed() <= AIAnalyzer.MAX_EVENTS);
    }
}
