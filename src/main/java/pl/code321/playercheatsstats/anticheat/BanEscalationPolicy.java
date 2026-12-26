package pl.code321.playercheatsstats.anticheat;

/**
 * Escalating ban schedule. The count is the player's lifetime number of
 * anticheat bans, persisted by UUID by AnticheatManager.
 */
public final class BanEscalationPolicy {
    private BanEscalationPolicy() {
    }

    public static int daysForBanNumber(int banNumber) {
        if (banNumber <= 0) {
            throw new IllegalArgumentException("banNumber must be positive");
        }
        if (banNumber == 1) return 7;
        if (banNumber == 2) return 8;
        return 20;
    }
}
