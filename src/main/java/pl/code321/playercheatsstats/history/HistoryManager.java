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
                int[] categories = Arrays.stream(r.getString(4).split(",")).mapToInt(Integer::parseInt).toArray();
                result.add(new ProfileData.Snapshot(r.getLong(1), r.getInt(2), r.getInt(3), categories));
            }
        }
        return result;
    }

    public List<ProfileData.Session> sessions(Connection c, UUID uuid) throws SQLException {
        List<ProfileData.Session> result = new ArrayList<>();
        try (PreparedStatement s = DatabaseManager.prepare(c,
                "SELECT start,ended FROM sessions WHERE uuid=? ORDER BY start DESC LIMIT 200", uuid.toString());
             ResultSet r = s.executeQuery()) {
            while (r.next()) result.add(new ProfileData.Session(r.getLong(1), r.getLong(2)));
        }
        return result;
    }

    public void purge(Connection c, long evidenceBefore, long historyBefore, long ipBefore) throws SQLException {
        DatabaseManager.update(c, "DELETE FROM evidence WHERE time<?", evidenceBefore);
        DatabaseManager.update(c, "DELETE FROM score_history WHERE time<?", historyBefore);
        DatabaseManager.update(c, "DELETE FROM sessions WHERE ended<?", historyBefore);
        DatabaseManager.update(c, "DELETE FROM observations WHERE time<?", historyBefore);
        DatabaseManager.update(c, "DELETE FROM ip_hashes WHERE last_seen<?", ipBefore);
    }
}