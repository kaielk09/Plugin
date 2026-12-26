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
    @Test
    void irregularSwingTimingIsNotFlaggedAsStableAutomation() {
        var events = new java.util.ArrayList<AIAnalyzer.Event>();
        for (int i = 0; i < 40; i++) {
            events.add(new AIAnalyzer.Event(1_000L + i * 100L + (i % 2) * 25L,
                    AIAnalyzer.EventType.PLAYER_SWING));
        }
        var world = java.util.UUID.randomUUID();
        var frame = new pl.code321.playercheatsstats.replay.ReplayFrame(
                1_000L, world, 0, 64, 0, 0, 0, 0, 0, 0, true);
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 1_000L, "AIM_TEST", "", List.of(frame), events);
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("AUTOCLICKER_TIMING")).findFirst().orElseThrow();
        assertEquals(AIAnalyzer.PatternStatus.NO_PATTERN, finding.status());
    }

    @Test
    void twoWeakIndependentSignalsDoNotBecomeRepeatedSignalByCountAlone() {
        var findings = List.of(
                new AIAnalyzer.Finding("MOVEMENT_SPEED_OUTLIER", AIAnalyzer.PatternStatus.WEAK_SIGNAL,
                        20, 3, List.of("movement")),
                new AIAnalyzer.Finding("AUTOCLICKER_TIMING", AIAnalyzer.PatternStatus.WEAK_SIGNAL,
                        20, 30, List.of("rhythm"))
        );
        var result = SignalFusion.summarize(findings);
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, result.status());
        assertEquals(25, result.signalStrength());
    }

    @Test
    void correlatedCrystalAndAnchorSignalsShareOneFusionDomain() {
        var findings = List.of(
                new AIAnalyzer.Finding("AUTOCRYSTAL", AIAnalyzer.PatternStatus.REPEATED_SIGNAL,
                        40, 2, List.of("crystal")),
                new AIAnalyzer.Finding("AUTOANCHOR", AIAnalyzer.PatternStatus.WEAK_SIGNAL,
                        25, 1, List.of("anchor"))
        );
        var result = SignalFusion.summarize(findings);
        assertEquals(40, result.signalStrength());
        assertEquals(1, result.matchedSequences());
        assertEquals(AIAnalyzer.PatternStatus.REPEATED_SIGNAL, result.status());
    }

    @Test
    void oneStrongRepeatedPatternCanRaiseReviewPriority() {
        var findings = List.of(new AIAnalyzer.Finding(
                "AUTOTOTEM", AIAnalyzer.PatternStatus.REPEATED_SIGNAL, 45, 3,
                List.of("powtarzalne wymiany")));
        var result = SignalFusion.summarize(findings);
        assertEquals(AIAnalyzer.PatternStatus.REPEATED_SIGNAL, result.status());
        assertEquals(45, result.signalStrength());
    }

    @Test
    void replayAnalysisFindsRegularSwingTimingAsWeakSignal() {
        var events = new java.util.ArrayList<AIAnalyzer.Event>();
        for (int i = 0; i < 30; i++) {
            events.add(new AIAnalyzer.Event(1_000L + i * 100L, AIAnalyzer.EventType.PLAYER_SWING));
        }
        var world = java.util.UUID.randomUUID();
        var frame = new pl.code321.playercheatsstats.replay.ReplayFrame(
                1_000L, world, 0, 64, 0, 0, 0, 0, 0, 0, true);
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 1_000L, "AIM_TEST", "", List.of(frame), events);
        var result = analyzer.analyzeReplay(clip);
        var finding = result.findings().stream()
                .filter(item -> item.patternId().equals("AUTOCLICKER_TIMING")).findFirst().orElseThrow();
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
    }

    @Test
    void replayAnalysisFindsCrystalBurstButDoesNotCallItProof() {
        var events = new java.util.ArrayList<AIAnalyzer.Event>();
        for (int i = 0; i < 8; i++) {
            events.add(new AIAnalyzer.Event(2_000L + i * 100L, AIAnalyzer.EventType.CRYSTAL_USE));
        }
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 2_000L, "CRYSTAL_USE_BURST", "", List.of(), events);
        var result = analyzer.analyzeReplay(clip);
        var finding = result.findings().stream()
                .filter(item -> item.patternId().equals("AUTOCRYSTAL")).findFirst().orElseThrow();
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
        assertTrue(finding.reasons().stream().anyMatch(reason -> reason.contains("nie potwierdza")));
    }

    @Test
    void movementOutlierRequiresSeveralContinuousIntervals() {
        var world = java.util.UUID.randomUUID();
        var frames = new java.util.ArrayList<pl.code321.playercheatsstats.replay.ReplayFrame>();
        for (int i = 0; i < 6; i++) {
            frames.add(new pl.code321.playercheatsstats.replay.ReplayFrame(
                    1_000L + i * 100L, world, i * 1.5, 64, 0, 0, 0, 0, 0, 0, false));
        }
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 1_000L, "MOVEMENT_TEST", "", frames, List.of());
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("MOVEMENT_SPEED_OUTLIER"))
                .findFirst().orElseThrow();
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
    }

    @Test
    void oneTotemReplacementCannotMatchTwoActivationEvents() {
        var events = List.of(
                new AIAnalyzer.Event(1_000L, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(1_100L, AIAnalyzer.EventType.TOTEM_POP),
                new AIAnalyzer.Event(1_500L, AIAnalyzer.EventType.OFFHAND_TOTEM_REPLACED)
        );
        var finding = analyzer.analyze(events, 2_000L).findings().getFirst();
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
        assertEquals(1, finding.matchedSequences());
        assertEquals(20, finding.signalStrength());
    }

    @Test
    void knockbackAndRespawnEventsSuppressMovementSpeedSignals() {
        var world = java.util.UUID.randomUUID();
        var frames = new java.util.ArrayList<pl.code321.playercheatsstats.replay.ReplayFrame>();
        for (int i = 0; i < 6; i++) {
            frames.add(new pl.code321.playercheatsstats.replay.ReplayFrame(
                    1_000L + i * 100L, world, i * 1.5, 64, 0, 0, 0, 0, 0, 0, false));
        }
        var events = List.of(new AIAnalyzer.Event(1_250L, AIAnalyzer.EventType.PLAYER_VELOCITY));
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 1_000L, "KNOCKBACK_TEST", "", frames, events);
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("MOVEMENT_SPEED_OUTLIER"))
                .findFirst().orElseThrow();
        assertNotEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
    }

    @Test
    void movementTeleportDiscontinuityIsNotCountedAsSpeedEvidence() {
        var world = java.util.UUID.randomUUID();
        var frames = List.of(
                new pl.code321.playercheatsstats.replay.ReplayFrame(1_000L, world, 0, 64, 0, 0, 0, 0, 0, 0, false),
                new pl.code321.playercheatsstats.replay.ReplayFrame(1_100L, world, 100, 64, 0, 0, 0, 0, 0, 0, false),
                new pl.code321.playercheatsstats.replay.ReplayFrame(1_200L, world, 101, 64, 0, 0, 0, 0, 0, 0, false)
        );
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 1_000L, "TELEPORT_TEST", "", frames, List.of());
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("MOVEMENT_SPEED_OUTLIER"))
                .findFirst().orElseThrow();
        assertNotEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
    }

    @Test
    void movementExemptionSuppressesSpeedSignalAroundTeleport() {
        var world = java.util.UUID.randomUUID();
        var frames = new java.util.ArrayList<pl.code321.playercheatsstats.replay.ReplayFrame>();
        for (int i = 0; i < 6; i++) {
            frames.add(new pl.code321.playercheatsstats.replay.ReplayFrame(
                    1_000L + i * 100L, world, i * 1.5, 64, 0, 0, 0, 0, 0, 0, false));
        }
        var events = List.of(new AIAnalyzer.Event(1_250L, AIAnalyzer.EventType.PLAYER_TELEPORT));
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 1_000L, "TELEPORT_TEST", "", frames, events);
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("MOVEMENT_SPEED_OUTLIER"))
                .findFirst().orElseThrow();
        assertNotEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
    }

    @Test
    void replayFindsFastMiningBurstAsWeakSignal() {
        var events = new java.util.ArrayList<AIAnalyzer.Event>();
        for (int i = 0; i < 12; i++) {
            events.add(new AIAnalyzer.Event(2_000L + i * 100L, AIAnalyzer.EventType.BLOCK_BREAK));
        }
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 2_000L, "FAST_BREAK", "", List.of(), events);
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("FAST_MINING")).findFirst().orElseThrow();
        assertEquals(AIAnalyzer.PatternStatus.WEAK_SIGNAL, finding.status());
    }

    @Test
    void replayFindsRepeatedPlacementBurstsAsRepeatedSignal() {
        var events = new java.util.ArrayList<AIAnalyzer.Event>();
        for (int i = 0; i < 12; i++) {
            events.add(new AIAnalyzer.Event(2_000L + i * 80L, AIAnalyzer.EventType.BLOCK_PLACE));
            events.add(new AIAnalyzer.Event(5_000L + i * 80L, AIAnalyzer.EventType.BLOCK_PLACE));
        }
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 2_000L, "SCAFFOLD_PATTERN", "", List.of(), events);
        var finding = analyzer.analyzeReplay(clip).findings().stream()
                .filter(item -> item.patternId().equals("FAST_PLACE")).findFirst().orElseThrow();
        assertEquals(AIAnalyzer.PatternStatus.REPEATED_SIGNAL, finding.status());
    }

    @Test
    void replayWithoutEventsDoesNotInventCheatFindings() {
        var clip = new pl.code321.playercheatsstats.replay.ReplayClip(
                java.util.UUID.randomUUID(), 2_000L, "SPEED_SUSTAINED", "", List.of(), List.of());
        var result = analyzer.analyzeReplay(clip);
        assertEquals(AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, result.findings().getFirst().status());
    }
}
