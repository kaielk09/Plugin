package pl.code321.playercheatsstats.evidence;

import pl.code321.playercheatsstats.database.DatabaseManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Evidence;
import pl.code321.playercheatsstats.score.SuspicionScoreManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class EvidenceManager {
    private final DatabaseManager database;
    private final SuspicionScoreManager scores;
    private final long cooldownMillis;
    private final int maxLoaded;
    private final Map<String, Long> lastRecorded = new ConcurrentHashMap<>();

    public EvidenceManager(DatabaseManager database, SuspicionScoreManager scores, long cooldownMillis, int maxLoaded) {
        this.database = database;
        this.scores = scores;
        this.cooldownMillis = Math.max(1000, cooldownMillis);
        this.maxLoaded = Math.max(10, maxLoaded);
    }

    /** Returns false when the same kind of event was already counted recently. */
    public CompletableFuture<Boolean> record(UUID uuid, AnomalyType type, double quality, String context, long now) {
        String key = uuid + ":" + type;
        Long last = lastRecorded.get(key);
        if (last != null && now - last < cooldownMillis) return CompletableFuture.completedFuture(false);
        lastRecorded.put(key, now);
        return database.submit(c -> {
            List<Evidence> before = load(c, uuid);
            Evidence added = new Evidence(0, uuid, now, type, type.severity(), quality, context, 0);
            List<Evidence> after = new ArrayList<>(before);
            after.add(added);
            int impact = scores.impact(after, added, now);
            return DatabaseManager.update(c, "INSERT OR IGNORE INTO evidence(uuid,time,category,type,severity,quality,"
                            + "context,impact,fingerprint) VALUES(?,?,?,?,?,?,?,?,?)",
                    uuid.toString(), now, type.category().name(), type.name(), type.severity(), quality, context,
                    impact, key + ":" + now / cooldownMillis) > 0;
        });
    }

    public List<Evidence> load(Connection c, UUID uuid) throws SQLException {
        List<Evidence> result = new ArrayList<>();
        try (PreparedStatement s = DatabaseManager.prepare(c,
                "SELECT id,time,type,severity,quality,context,impact FROM evidence WHERE uuid=? ORDER BY time DESC LIMIT ?",
                uuid.toString(), maxLoaded);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                result.add(new Evidence(r.getLong(1), uuid, r.getLong(2), AnomalyType.valueOf(r.getString(3)),
                        r.getDouble(4), r.getDouble(5), r.getString(6), r.getDouble(7)));
            }
        }
        return result;
    }

    public void cleanupCooldowns(long now) {
        lastRecorded.values().removeIf(time -> now - time > cooldownMillis);
    }
}