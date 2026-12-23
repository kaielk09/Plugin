package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AutoTotemTimingTest {
    @Test
    void acceptsReplacementInsideConfiguredWindow() {
        assertTrue(InteractionAnalyzer.isFastTotemReplacement(2_000, 1_000, 1_000));
    }

    @Test
    void rejectsReplacementOutsideConfiguredWindow() {
        assertFalse(InteractionAnalyzer.isFastTotemReplacement(2_001, 1_000, 1_000));
    }

    @Test
    void rejectsMissingOrFuturePopTimestamp() {
        assertFalse(InteractionAnalyzer.isFastTotemReplacement(2_000, 0, 1_000));
        assertFalse(InteractionAnalyzer.isFastTotemReplacement(1_000, 2_000, 1_000));
    }
}
