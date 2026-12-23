package pl.code321.playercheatsstats.detection;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class CheatCatalogTest {
    @Test
    void everyCatalogueEntryHasUniqueIdAndHonestCoverage() {
        var ids = new HashSet<String>();
        assertTrue(CheatCatalog.entries().size() >= 50);
        for (var entry : CheatCatalog.entries()) {
            assertNotNull(entry.id());
            assertFalse(entry.id().isBlank());
            assertTrue(ids.add(entry.id()), "Duplicate cheat id: " + entry.id());
            assertNotNull(entry.family());
            assertNotNull(entry.coverage());
            assertFalse(entry.observedSignal().isBlank());
            assertFalse(entry.limitation().isBlank());
        }
    }

    @Test
    void autoTotemBelongsToCombatAndHasOnlyPartialCoverage() {
        var autototem = CheatCatalog.entries().stream()
                .filter(e -> e.id().equals("autototem")).findFirst().orElseThrow();
        assertEquals(CheatCatalog.Family.COMBAT, autototem.family());
        assertEquals(CheatCatalog.Coverage.PARTIAL_SIGNAL, autototem.coverage());
    }

    @Test
    void packetOnlyFamiliesAreNotClaimedAsPaperDetections() {
        var timer = CheatCatalog.entries().stream().filter(e -> e.id().equals("timer")).findFirst().orElseThrow();
        var freecam = CheatCatalog.entries().stream().filter(e -> e.id().equals("freecam")).findFirst().orElseThrow();
        assertEquals(CheatCatalog.Coverage.PACKET_INTEGRATION_REQUIRED, timer.coverage());
        assertEquals(CheatCatalog.Coverage.PACKET_INTEGRATION_REQUIRED, freecam.coverage());
    }
}
