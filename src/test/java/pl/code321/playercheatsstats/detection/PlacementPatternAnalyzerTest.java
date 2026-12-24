package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlacementPatternAnalyzerTest {
    @Test
    void acceptsRepeatedMovingBehindFeetGeometry() {
        assertTrue(PlacementPatternAnalyzer.isScaffoldLikeGeometry(0.22, 0.8, -0.5, -0.85));
    }

    @Test
    void rejectsStationaryBuilding() {
        assertFalse(PlacementPatternAnalyzer.isScaffoldLikeGeometry(0.0, 0.8, -0.5, -0.85));
    }

    @Test
    void rejectsPlacementInFrontOfPlayer() {
        assertFalse(PlacementPatternAnalyzer.isScaffoldLikeGeometry(0.22, 0.8, -0.5, 0.85));
    }

    @Test
    void rejectsDistantOrHighPlacement() {
        assertFalse(PlacementPatternAnalyzer.isScaffoldLikeGeometry(0.22, 2.2, -0.5, -0.85));
        assertFalse(PlacementPatternAnalyzer.isScaffoldLikeGeometry(0.22, 0.8, 1.0, -0.85));
    }
}
