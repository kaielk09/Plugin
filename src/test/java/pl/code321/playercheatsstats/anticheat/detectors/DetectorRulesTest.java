package pl.code321.playercheatsstats.anticheat.detectors;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DetectorRulesTest {
    @Test void allThirtyNineRulesAreRegistered() {
        assertEquals(39, DetectorRegistry.implementationCount());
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
    @Test void advancedPacketAndStateRulesWork() {
        assertTrue(PacketStateCheck.valid(false, false, false));
        assertTrue(PacketStateCheck.invalidFiniteState(Double.NaN, 0, 0, 0, 0));
        assertTrue(PositionDeltaCheck.exceeds(20, 0, 0, 8, 4));
        assertEquals(5.0, PositionDeltaCheck.horizontal(3, 4), 0.0001);
        assertTrue(RotationDeltaCheck.exceeds(0, 190, 0, 0, 90, 90));
        assertEquals(-170f, RotationDeltaCheck.wrap(190), 0.001f);
        assertTrue(GroundTransitionCheck.suspicious(true, false, 5, 5));
        assertEquals(0, GroundTransitionCheck.nextMismatchCount(true, true, 4));
        assertTrue(PacketSequenceCheck.outOfOrder(4, 4));
        assertTrue(PacketSequenceCheck.gapTooLarge(20, 1, 10));
        assertTrue(PacketBurstWindowCheck.overloaded(100, 1000, 80));
        assertEquals(100, PacketBurstWindowCheck.normalizedRate(100, 1000));
        assertTrue(ActionOrderCheck.attackBeforeSpawn(4, 5));
        assertTrue(ActionOrderCheck.actionOutsideSession(2, 3, -1));
        assertTrue(MovementConsistencyCheck.impossibleGroundRise(true, 1, 0.1));
        assertTrue(MovementConsistencyCheck.stationaryClaimMismatch(1, 0, 0, false));
        assertTrue(InteractionStateCheck.invalidTargetState(true, false, true));
        assertTrue(InteractionStateCheck.impossibleReach(5, 4));
    }
}
