package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Evidence;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DetectionConfidenceTest {
    private Evidence evidence(long id, long time, double severity, double quality, String context) {
        return new Evidence(id, UUID.randomUUID(), time, AnomalyType.REACH, severity, quality, context, 0);
    }

    @Test
    void confidenceAlwaysStaysBetweenZeroAndOneHundred() {
        Evidence low = evidence(1, 1000, 0, 0, "");
        Evidence high = evidence(2, 1000, 1, 1, "");
        assertEquals(0, DetectionConfidence.calculate(low, List.of(low)));
        assertEquals(100, DetectionConfidence.calculate(high, List.of(high)));
    }

    @Test
    void repeatedSameTypeSignalsIncreaseConfidence() {
        Evidence target = evidence(1, 10_000, 0.7, 0.7, "");
        Evidence second = evidence(2, 11_000, 0.7, 0.7, "");
        int one = DetectionConfidence.calculate(target, List.of(target));
        int repeated = DetectionConfidence.calculate(target, List.of(target, second));
        assertTrue(repeated > one);
    }

    @Test
    void extremeServerSideSignalGetsOneHundredPercentSignalConfidence() {
        Evidence extreme = evidence(1, 1000, 0.9, 0.9, "[EXTREME_REACH] server-side threshold");
        assertEquals(100, DetectionConfidence.calculate(extreme, List.of(extreme)));
        assertEquals("CONFIRMED_SIGNAL", DetectionConfidence.band(100));
    }

    @Test
    void bandsCoverTheWholeZeroToOneHundredRange() {
        assertEquals("VERY_LOW", DetectionConfidence.band(0));
        assertEquals("LOW", DetectionConfidence.band(25));
        assertEquals("MEDIUM", DetectionConfidence.band(50));
        assertEquals("HIGH", DetectionConfidence.band(75));
        assertEquals("VERY_HIGH", DetectionConfidence.band(90));
        assertEquals("CONFIRMED_SIGNAL", DetectionConfidence.band(100));
    }
}
