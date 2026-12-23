package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ServerConditionsTest {
    private final ServerConditions conditions = new ServerConditions(17, 300);
    private final ServerConditions stricter = new ServerConditions(17, 300, 45);

    @Test
    void rejectsLagAndExcessivePingMeasurements() {
        assertEquals(0, conditions.quality(16.9, 20, 40));
        assertEquals(0, conditions.quality(20, 61, 40));
        assertEquals(0, conditions.quality(20, 20, 301));
    }

    @Test
    void reducesQualityInsteadOfRejectingModeratePingAndLoad() {
        assertTrue(conditions.quality(18, 46, 100) > 0);
        assertTrue(conditions.quality(18, 46, 100) < 1);
    }

    @Test
    void usesConfiguredMsptLimitInsteadOfHardcodedLimit() {
        assertEquals(0, stricter.quality(20, 46, 40));
        assertTrue(stricter.quality(20, 30, 40) > 0);
    }

    @Test
    void rejectsInvalidMeasurements() {
        assertEquals(0, conditions.quality(Double.NaN, 20, 50));
        assertEquals(0, conditions.quality(20, Double.POSITIVE_INFINITY, 50));
        assertEquals(0, conditions.quality(20, 20, -1));
    }
}
