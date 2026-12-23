package pl.code321.playercheatsstats.baseline;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BaselineStatTest {
    @Test
    void doesNotJudgePlayersBeforeThirtySamples() {
        BaselineStat stat = BaselineStat.EMPTY;
        for (int i = 0; i < BaselineStat.MIN_SAMPLES - 1; i++) stat = stat.add(10);
        assertEquals(0, stat.zScore(100), 0.0001);
    }

    @Test
    void usesRunningMeanAndStableDeviationFloor() {
        BaselineStat stat = BaselineStat.EMPTY;
        for (int i = 0; i < 40; i++) stat = stat.add(10);
        assertEquals(10, stat.mean(), 0.0001);
        assertTrue(Double.isFinite(stat.zScore(20)));
        assertTrue(stat.zScore(20) > 0);
    }
}