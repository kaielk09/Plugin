package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StatsTest {
    @Test
    void yawDeltaUsesShortestPathAcrossWraparound() {
        assertEquals(2.0f, Stats.yawDelta(179f, -179f), 0.0001f);
        assertEquals(-2.0f, Stats.yawDelta(-179f, 179f), 0.0001f);
    }

    @Test
    void variationIsHighForInsufficientDataAndZeroMean() {
        assertEquals(1.0, Stats.variation(List.of(10)), 0.0001);
        assertEquals(1.0, Stats.variation(List.of(0, 0)), 0.0001);
    }

    @Test
    void distanceToBoxUsesNearestSurfaceInsteadOfTheCenter() {
        assertEquals(2.0, Stats.distanceToBox(0, 0, 0, 2, -1, -1, 4, 1, 1), 0.0001);
        assertEquals(0.0, Stats.distanceToBox(3, 0, 0, 2, -1, -1, 4, 1, 1), 0.0001);
        assertEquals(Math.sqrt(3), Stats.distanceToBox(0, 0, 0, 1, 1, 1, 2, 2, 2), 0.0001);
    }

    @Test
    void pitchOnlyChangesAreNotLostByTheRotationModel() {
        assertEquals(38.0f, Stats.pitchDelta(-20.0f, 18.0f), 0.0001f);
        assertEquals(-25.0f, Stats.pitchDelta(30.0f, 5.0f), 0.0001f);
    }

    @Test
    void identicalRotationStepsIgnoreTinyNoise() {
        assertEquals(4, Stats.identicalSteps(List.of(4.0f, 4.0f, 4.0f, 4.0f, 0.5f, -1.0f)));
    }
}