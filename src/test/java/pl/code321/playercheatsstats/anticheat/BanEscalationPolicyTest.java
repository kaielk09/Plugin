package pl.code321.playercheatsstats.anticheat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BanEscalationPolicyTest {
    @Test
    void firstBanIsSevenDays() {
        assertEquals(7, BanEscalationPolicy.daysForBanNumber(1));
    }

    @Test
    void secondBanIsEightDays() {
        assertEquals(8, BanEscalationPolicy.daysForBanNumber(2));
    }

    @Test
    void thirdAndLaterBansAreTwentyDays() {
        assertEquals(20, BanEscalationPolicy.daysForBanNumber(3));
        assertEquals(20, BanEscalationPolicy.daysForBanNumber(4));
        assertEquals(20, BanEscalationPolicy.daysForBanNumber(100));
    }

    @Test
    void zeroOrNegativeBanNumberIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> BanEscalationPolicy.daysForBanNumber(0));
        assertThrows(IllegalArgumentException.class,
                () -> BanEscalationPolicy.daysForBanNumber(-1));
    }
}
