package pl.code321.playercheatsstats.score;

import org.junit.jupiter.api.Test;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.model.Evidence;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SuspicionScoreManagerTest {
    private final SuspicionScoreManager manager =
            new SuspicionScoreManager(new ScoreSettings(7, 3, 0.75, 300));

    @Test
    void noEvidenceMeansZeroSuspicionAndConfidenceGrowsWithObservations() {
        var score = manager.calculate(List.of(), Map.of(Category.MOVEMENT, 300L), 1_000_000L);
        assertEquals(0, score.score());
        assertTrue(score.confidence() > 0);
    }

    @Test
    void oneObservationCannotCreateCriticalScore() {
        var evidence = new Evidence(1, UUID.randomUUID(), 1_000_000L,
                AnomalyType.HOVER, 0.75, 0.8, "test", 0);
        var score = manager.calculate(List.of(evidence), Map.of(Category.MOVEMENT, 1L), 1_000_000L);
        assertTrue(score.score() < 80);
    }

    @Test
    void oneConfirmedExtremeReachHitImmediatelyCreatesCriticalScore() {
        var evidence = new Evidence(2, UUID.randomUUID(), 1_000_000L,
                AnomalyType.REACH, 0.65, 0.65,
                "[EXTREME_REACH] one server-measured hit far beyond allowed reach", 0);
        var score = manager.calculate(List.of(evidence), Map.of(Category.COMBAT, 1L), 1_000_000L);
        assertEquals(99, score.score());
        assertEquals(99, score.categories().get(Category.COMBAT).score());
    }

    @Test
    void oneConfirmedExtremeCobwebSpeedHitImmediatelyCreatesCriticalScore() {
        var evidence = new Evidence(3, UUID.randomUUID(), 1_000_000L,
                AnomalyType.COBWEB_SPEED, 0.90, 0.90,
                "[EXTREME_COBWEB] server-measured movement far above cobweb limit", 0);
        var score = manager.calculate(List.of(evidence), Map.of(Category.MOVEMENT, 1L), 1_000_000L);
        assertEquals(99, score.score());
        assertEquals(99, score.categories().get(Category.MOVEMENT).score());
    }

    @Test
    void twoFiftyPercentCategoriesDoNotAddUpToOneHundred() {
        var combined = SuspicionScoreManager.combineOverall(List.of(
                new pl.code321.playercheatsstats.model.CategoryScore(Category.COMBAT, 50, 80, 10, 2),
                new pl.code321.playercheatsstats.model.CategoryScore(Category.MOVEMENT, 50, 80, 10, 2)));
        assertEquals(59, combined);
        assertTrue(combined < 100);
    }

    @Test
    void oldEvidenceDecays() {
        var evidence = new Evidence(1, UUID.randomUUID(), 1_000_000L,
                AnomalyType.HOVER, 0.75, 0.8, "test", 0);
        int recent = manager.categoryScore(List.of(evidence), 1_000_000L);
        int old = manager.categoryScore(List.of(evidence), 1_000_000L + 28L * 86_400_000L);
        assertTrue(old < recent);
    }
}