package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PacketRateListenerTest {
    @Test
    void packetRateThresholdIsConservative() {
        assertTrue(PacketRateListener.isRateSuspicious(60));
        assertFalse(PacketRateListener.isRateSuspicious(59));
        assertFalse(PacketRateListener.isRateSuspicious(20));
    }
}
