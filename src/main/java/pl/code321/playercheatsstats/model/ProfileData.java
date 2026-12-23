package pl.code321.playercheatsstats.model;

import java.util.List;
import java.util.UUID;

public record ProfileData(Profile profile, CheatSuspicionScore score, List<Evidence> evidence,
                          List<Session> sessions, List<Snapshot> history, List<AltLink> alts,
                          List<String> reports) {

    public record Profile(UUID uuid, String name, long firstJoin, long lastJoin, long playtime, int sessions) {
    }

    public record Session(long start, long end) {
    }

    public record Snapshot(long time, int score, int confidence, int[] categories) {
    }

    public record AltLink(UUID uuid, String name, long firstSeen, long lastSeen, int sharedHashes,
                          int accountsOnNetwork, long overlap, int confidence) {
    }
}