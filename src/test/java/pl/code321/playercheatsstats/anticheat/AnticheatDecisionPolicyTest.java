package pl.code321.playercheatsstats.anticheat;

import org.junit.jupiter.api.Test;
import pl.code321.playercheatsstats.model.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AnticheatDecisionPolicyTest {
    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    private static final AnticheatDecisionPolicy.Thresholds STRICT =
            new AnticheatDecisionPolicy.Thresholds(97, 95, 500, 3, 85, 6, 2, 900);

    @Test
    void twoDifferentProtocolViolationsSeparatedInTimeQualify() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 2_000, AnomalyType.INVALID_MOVEMENT_PACKET, "impossible position"),
                evidence(now - 1_000, AnomalyType.INVALID_ROTATION_PACKET, "impossible rotation")));

        assertTrue(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void protocolViolationsFromTheSameTickDoNotQualify() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 100, AnomalyType.INVALID_MOVEMENT_PACKET, "impossible position"),
                evidence(now - 100, AnomalyType.INVALID_ROTATION_PACKET, "impossible rotation")));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void confirmedGrimSetbackThresholdQualifiesImmediately() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                new Evidence(0, PLAYER, now - 100, AnomalyType.GRIM_MOVEMENT,
                        AnomalyType.GRIM_MOVEMENT.severity(), 0.99,
                        "Grim AC; setback VL reached", 0)));

        assertTrue(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void ordinaryGrimFlagBelowSetbackThresholdDoesNotBypassAggregateRequirements() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                new Evidence(0, PLAYER, now - 100, AnomalyType.GRIM_MOVEMENT,
                        AnomalyType.GRIM_MOVEMENT.severity(), 0.82,
                        "Grim AC; below setback VL", 0)));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void movementHeuristicsCannotBypassAggregateEvidenceRequirements() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 2_000, AnomalyType.HOVER, "possible hover"),
                evidence(now - 1_000, AnomalyType.IMPOSSIBLE_ASCENT, "possible ascent")));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void oneProtocolViolationDoesNotImmediatelyBan() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 1_000, AnomalyType.INVALID_MOVEMENT_PACKET, "impossible position")));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void repeatedSameProtocolViolationNeedsThreeOccurrencesAcrossTenSeconds() {
        long now = System.currentTimeMillis();
        ProfileData shortBurst = profile(now, List.of(
                evidence(now - 3_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 2_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 1_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet")));
        ProfileData sustained = profile(now, List.of(
                evidence(now - 12_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 6_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 1_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet")));

        assertFalse(AnticheatDecisionPolicy.qualifies(shortBurst, STRICT, now));
        assertTrue(AnticheatDecisionPolicy.qualifies(sustained, STRICT, now));
    }

    @Test
    void staleProtocolEvidenceDoesNotQualify() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 3_600_000, AnomalyType.INVALID_MOVEMENT_PACKET, "old position"),
                evidence(now - 3_500_000, AnomalyType.INVALID_ROTATION_PACKET, "old rotation")));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    private static Evidence evidence(long time, AnomalyType type, String context) {
        return new Evidence(0, PLAYER, time, type, type.severity(), type.quality(), context, 0);
    }

    private static ProfileData profile(long now, List<Evidence> evidence) {
        CheatSuspicionScore score = new CheatSuspicionScore(0, 0, 0, now, Map.of());
        ProfileData.Profile player = new ProfileData.Profile(PLAYER, "TestPlayer", now, now, 0, 1);
        return new ProfileData(player, score, evidence, List.of(), List.of(), List.of(), List.of());
    }
}
