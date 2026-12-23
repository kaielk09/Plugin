package pl.code321.playercheatsstats.baseline;

import pl.code321.playercheatsstats.database.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class BaselineManager {
    private final DatabaseManager database;

    public BaselineManager(DatabaseManager database) {
        this.database = database;
    }

    /**
     * Compares a one-minute value with the player's history. The value is learned only when the minute had no
     * anomaly and it is not itself an outlier.
     */
    public CompletableFuture<Double> observe(UUID uuid, String metric, double value, boolean clean,
                                             double outlier, long now) {
        return database.submit(c -> {
            BaselineStat stat = BaselineStat.EMPTY;
            try (PreparedStatement s = DatabaseManager.prepare(c,
                    "SELECT n,mean,m2 FROM baselines WHERE uuid=? AND metric=?", uuid.toString(), metric);
                 ResultSet r = s.executeQuery()) {
                if (r.next()) stat = new BaselineStat(r.getLong(1), r.getDouble(2), r.getDouble(3));
            }
            double z = stat.zScore(value);
            DatabaseManager.update(c, "INSERT INTO observations VALUES(?,?,?,?)", uuid.toString(), now, metric, value);
            if (clean && z < outlier) {
                BaselineStat next = stat.add(value);
                DatabaseManager.update(c, "INSERT OR REPLACE INTO baselines VALUES(?,?,?,?,?)",
                        uuid.toString(), metric, next.n(), next.mean(), next.m2());
            }
            return z;
        });
    }
}