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
    void twoIndependentCriticalSignalsQualifyWithoutHundredsOfObservations() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 2_000, AnomalyType.HOVER, "sustained hover"),
                evidence(now - 1_000, AnomalyType.IMPOSSIBLE_ASCENT, "impossible ascent")));

        assertTrue(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void twoCriticalSignalsFromTheSameTickDoNotImmediatelyBan() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 100, AnomalyType.HOVER, "hover"),
                evidence(now - 100, AnomalyType.IMPOSSIBLE_ASCENT, "ascent")));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void oneCriticalSignalDoesNotImmediatelyBan() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 1_000, AnomalyType.HOVER, "single hover sample")));

        assertFalse(AnticheatDecisionPolicy.qualifies(profile, STRICT, now));
    }

    @Test
    void repeatedSameCriticalSignalNeedsThreeIndependentOccurrences() {
        long now = System.currentTimeMillis();
        ProfileData two = profile(now, List.of(
                evidence(now - 3_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 2_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet")));
        ProfileData three = profile(now, List.of(
                evidence(now - 3_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 2_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet"),
                evidence(now - 1_000, AnomalyType.INVALID_MOVEMENT_PACKET, "invalid packet")));

        assertFalse(AnticheatDecisionPolicy.qualifies(two, STRICT, now));
        assertTrue(AnticheatDecisionPolicy.qualifies(three, STRICT, now));
    }

    @Test
    void staleEvidenceDoesNotQualify() {
        long now = System.currentTimeMillis();
        ProfileData profile = profile(now, List.of(
                evidence(now - 3_600_000, AnomalyType.HOVER, "old hover"),
                evidence(now - 3_500_000, AnomalyType.IMPOSSIBLE_ASCENT, "old ascent")));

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
