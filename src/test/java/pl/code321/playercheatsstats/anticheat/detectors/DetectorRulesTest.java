package pl.code321.playercheatsstats.anticheat.detectors;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DetectorRulesTest {
    @Test void allThirtyRulesAreRegistered() {
        assertEquals(30, DetectorRegistry.implementationCount());
    }
    @Test void packetPositionAndRotationRejectInvalidValues() {
        assertTrue(PacketPositionCheck.detect(0, 64, 0));
        assertFalse(PacketPositionCheck.detect(Double.NaN, 64, 0));
        assertTrue(PacketRotationCheck.detect(180, 90));
        assertFalse(PacketRotationCheck.detect(0, 91));
    }
    @Test void packetCadenceAndOrderingRulesWork() {
        assertTrue(PacketRateCheck.detect(25, 24));
        assertFalse(PacketRateCheck.detect(24, 24));
        assertTrue(PacketBurstCheck.detect(5, 5));
        assertTrue(DuplicateMovementCheck.detect(20, 20));
        assertTrue(PacketOrderCheck.detect(8, 8));
        assertFalse(PacketOrderCheck.detect(9, 8));
    }
    @Test void movementRulesWork() {
        assertTrue(GroundSpoofCheck.detect(8, 8));
        assertTrue(NoFallCheck.detect(8, false, false));
        assertFalse(NoFallCheck.detect(8, false, true));
        assertTrue(FlightCheck.detect(40, 0.01, false));
        assertTrue(MovementSpeedCheck.detect(9, 8));
        assertTrue(VerticalMotionCheck.detect(3, 2));
        assertTrue(CobwebSpeedCheck.detect(5, 3));
    }
    @Test void combatAndAimRulesWork() {
        assertTrue(ReachCheck.detect(4.2, 3.2));
        assertTrue(AttackRateCheck.detect(61, 3, 20));
        assertTrue(AttackIntervalCheck.detect(30, 0.01, 30, 0.035));
        assertTrue(MultiTargetCheck.detect(3, 3));
        assertTrue(OccludedHitCheck.detect(2, 2));
        assertTrue(AimSnapCheck.detect(70, 50));
        assertTrue(AimStepCheck.detect(14, 40, 14));
        assertTrue(AimLockCheck.detect(1.0, 15));
    }
    @Test void interactionAndMiningRulesWork() {
        assertTrue(FarInteractionCheck.detect(5, 4));
        assertTrue(InteractionRateCheck.detect(30, 0.01, 30, 160));
        assertTrue(PlaceRateCheck.detect(29, 2, 14));
        assertTrue(InventoryRateCheck.detect(51, 2, 25));
        assertTrue(FastBreakCheck.detect(100, 1000, 0));
        assertTrue(InvalidBreakCheck.detect(true, false, true));
        assertTrue(HiddenOreCheck.detect(300, 30, 0.08));
        assertTrue(NoSwingBreakCheck.detect(300, true));
        assertTrue(ScaffoldPatternCheck.detect(6, 0.1, 6));
        assertTrue(FastTotemCheck.detect(100, 1500));
    }
}
