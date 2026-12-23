package pl.code321.playercheatsstats.history;

import pl.code321.playercheatsstats.database.DatabaseManager;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.model.CheatSuspicionScore;
import pl.code321.playercheatsstats.model.ProfileData;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

public class HistoryManager {
    public void saveSnapshot(Connection c, UUID uuid, CheatSuspicionScore score) throws SQLException {
        String categories = Arrays.stream(Category.values())
                .map(cat -> String.valueOf(score.categories().get(cat).score()))
                .collect(Collectors.joining(","));
        DatabaseManager.update(c, "INSERT INTO score_history VALUES(?,?,?,?,?)",
                uuid.toString(), score.calculatedAt(), score.score(), score.confidence(), categories);
    }

    /** Newest first. */
    public List<ProfileData.Snapshot> snapshots(Connection c, UUID uuid) throws SQLException {
        List<ProfileData.Snapshot> result = new ArrayList<>();
        try (PreparedStatement s = DatabaseManager.prepare(c,
                "SELECT time,score,confidence,categories FROM score_history WHERE uuid=? ORDER BY time DESC LIMIT 200",
                uuid.toString());
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                int[] categories = parseCategories(r.getString(4));
                result.add(new ProfileData.Snapshot(r.getLong(1),
                        Math.max(0, Math.min(100, r.getInt(2))),
                        Math.max(0, Math.min(100, r.getInt(3))), categories));
            }
        }
        return result;
    }

    public List<ProfileData.Session> sessions(Connection c, UUID uuid) throws SQLException {
        List<ProfileData.Session> result = new ArrayList<>();
        try (PreparedStatement s = DatabaseManager.prepare(c,
                "SELECT start,ended FROM sessions WHERE uuid=? ORDER BY start DESC LIMIT 200", uuid.toString());
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                long start = r.getLong(1);
                long end = Math.max(start, r.getLong(2));
                result.add(new ProfileData.Session(start, end));
            }
        }
        return result;
    }

    private static int[] parseCategories(String raw) {
        int[] values = new int[Category.values().length];
        if (raw == null || raw.isBlank()) return values;
        String[] parts = raw.split(",");
        for (int i = 0; i < Math.min(parts.length, values.length); i++) {
            try {
                values[i] = Math.max(0, Math.min(100, Integer.parseInt(parts[i].trim())));
            } catch (NumberFormatException ignored) {
                values[i] = 0;
            }
        }
        return values;
    }

    public void purge(Connection c, long evidenceBefore, long historyBefore, long ipBefore) throws SQLException {
        DatabaseManager.update(c, "DELETE FROM evidence WHERE time<?", evidenceBefore);
        DatabaseManager.update(c, "DELETE FROM score_history WHERE time<?", historyBefore);
        DatabaseManager.update(c, "DELETE FROM sessions WHERE ended<?", historyBefore);
        DatabaseManager.update(c, "DELETE FROM observations WHERE time<?", historyBefore);
        DatabaseManager.update(c, "DELETE FROM ip_hashes WHERE last_seen<?", ipBefore);
    }
}