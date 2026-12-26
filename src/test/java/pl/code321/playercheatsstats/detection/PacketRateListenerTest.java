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
    void packetRateIsNormalizedAcrossUnevenWindows() {
        assertEquals(60, PacketRateListener.packetsPerSecond(60, 1_000));
        assertEquals(60, PacketRateListener.packetsPerSecond(90, 1_500));
        assertEquals(30, PacketRateListener.packetsPerSecond(60, 2_000));
        assertEquals(0, PacketRateListener.packetsPerSecond(10, 0));
        assertEquals(0, PacketRateListener.packetsPerSecond(-1, 1_000));
    }

    @Test
    void packetRateThresholdIsConservative() {
        assertTrue(PacketRateListener.isRateSuspicious(24));
        assertTrue(PacketRateListener.isRateSuspicious(40));
        assertFalse(PacketRateListener.isRateSuspicious(23));
        assertFalse(PacketRateListener.isRateSuspicious(20));
    }
}