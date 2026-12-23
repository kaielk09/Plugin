package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MiningAnalyzerTest {
    @Test
    void extremeFastBreakRequiresSlowServerEstimatedBlockAndLowLatency() {
        assertTrue(MiningAnalyzer.isExtremeFastBreak(12, 50, 120));
        assertFalse(MiningAnalyzer.isExtremeFastBreak(11, 50, 50));
        assertFalse(MiningAnalyzer.isExtremeFastBreak(20, 51, 50));
        assertFalse(MiningAnalyzer.isExtremeFastBreak(20, 10, 121));
        assertFalse(MiningAnalyzer.isExtremeFastBreak(0, 10, 10));
    }
}