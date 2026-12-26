package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PacketRateListenerTest {
    @Test
    void packetTelemetryTracksBoundedMovementAndRotationMetrics() {
        PacketTelemetry telemetry = new PacketTelemetry(1000, 24, 2, 5000);
        java.util.UUID id = java.util.UUID.randomUUID();
        telemetry.record(id, 0, true, 0, 64, 0, true, 179, 0);
        var snapshot = telemetry.record(id, 100, true, 3, 64, 4, true, -179, 10);
        assertEquals(5.0, snapshot.maxHorizontalDelta(), 0.0001);
        assertEquals(2.0f, snapshot.maxYawDelta(), 0.001f);
        assertEquals(10.0f, snapshot.maxPitchDelta(), 0.001f);
        telemetry.record(id, 200, true, 3, 64, 4, false, 0, 0);
        var repeated = telemetry.record(id, 300, true, 3, 64, 4, false, 0, 0);
        assertEquals(2, repeated.duplicatePositionPackets());
        assertEquals(1, telemetry.trackedPlayers());
        telemetry.forget(id);
        assertEquals(0, telemetry.trackedPlayers());
    }

    @Test
    void packetTelemetryRequiresSustainedRateAcrossWindows() {
        PacketTelemetry telemetry = new PacketTelemetry(1000, 24, 2, 5000);
        java.util.UUID id = java.util.UUID.randomUUID();
        for (int i = 0; i < 30; i++) telemetry.record(id, i * 10L, false, 0, 0, 0, false, 0, 0);
        var first = telemetry.record(id, 1000, false, 0, 0, 0, false, 0, 0);
        assertFalse(first.sustainedBurst());
        for (int i = 0; i < 30; i++) telemetry.record(id, 1010 + i * 10L, false, 0, 0, 0, false, 0, 0);
        var second = telemetry.record(id, 2000, false, 0, 0, 0, false, 0, 0);
        assertTrue(second.sustainedBurst());
    }

    @Test
    void packetTelemetryNormalizesRatesAndWrapsYaw() {
        assertEquals(60, PacketTelemetry.packetsPerSecond(90, 1500));
        assertEquals(-170.0f, PacketTelemetry.wrap(190), 0.001f);
        assertEquals(170.0f, PacketTelemetry.wrap(-190), 0.001f);
    }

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