package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PacketRateListenerTest {
    @Test
    void rejectsOnlyImpossibleCoordinates() {
        assertTrue(PacketRateListener.isInvalidPosition(Double.NaN, 64, 0));
        assertTrue(PacketRateListener.isInvalidPosition(30_000_001, 64, 0));
        assertTrue(PacketRateListener.isInvalidPosition(0, 64, Double.POSITIVE_INFINITY));
        assertFalse(PacketRateListener.isInvalidPosition(120, 80, -300));
    }

    @Test
    void rejectsNonFiniteOrOutOfRangeRotation() {
        assertTrue(PacketRateListener.isInvalidRotation(Float.NaN, 0));
        assertTrue(PacketRateListener.isInvalidRotation(0, Float.POSITIVE_INFINITY));
        assertTrue(PacketRateListener.isInvalidRotation(0, 90.1f));
        assertFalse(PacketRateListener.isInvalidRotation(179.9f, -90.0f));
    }

    @Test
    void packetRateThresholdIsConservative() {
        assertTrue(PacketRateListener.isRateSuspicious(60));
        assertFalse(PacketRateListener.isRateSuspicious(59));
        assertFalse(PacketRateListener.isRateSuspicious(20));
    }
}