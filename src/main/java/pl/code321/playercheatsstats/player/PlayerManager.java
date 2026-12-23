package pl.code321.playercheatsstats.player;

import pl.code321.playercheatsstats.alt.AltAccountManager;
import pl.code321.playercheatsstats.database.DatabaseManager;
import pl.code321.playercheatsstats.evidence.EvidenceManager;
import pl.code321.playercheatsstats.history.HistoryManager;
import pl.code321.playercheatsstats.model.*;
import pl.code321.playercheatsstats.report.ReportManager;
import pl.code321.playercheatsstats.score.SuspicionScoreManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerManager {
    private static final int NAME_CACHE = 5000;

    private final DatabaseManager database;
    private final EvidenceManager evidence;
    private final HistoryManager history;
    private final AltAccountManager alts;
    private final SuspicionScoreManager scores;
    private final ReportManager reports;
    /** Shares one in-flight database/profile assembly between viewers requesting the same UUID. */
    private final Map<UUID, CompletableFuture<Optional<ProfileData>>> inFlightLoads = new ConcurrentHashMap<>();
    private final Map<String, String> knownNames = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > NAME_CACHE;
        }
    });

    public PlayerManager(DatabaseManager database, EvidenceManager evidence, HistoryManager history,
                         AltAccountManager alts, SuspicionScoreManager scores, ReportManager reports) {
        this.database = database;
        this.evidence = evidence;
        this.history = history;
        this.alts = alts;
        this.scores = scores;
        this.reports = reports;
        database.submit(c -> {
            try (PreparedStatement s = DatabaseManager.prepare(c,
                    "SELECT name FROM players ORDER BY last_join DESC LIMIT ?", NAME_CACHE);
                 ResultSet r = s.executeQuery()) {
                while (r.next()) remember(r.getString(1));
            }
            return null;
        });
    }

    private void remember(String name) {
        knownNames.put(name.toLowerCase(Locale.ROOT), name);
    }

    public List<String> knownNames() {
        synchronized (knownNames) {
            return new ArrayList<>(knownNames.values());
        }
    }

    /** Returns the database id of the new session. */
    public CompletableFuture<Long> join(UUID uuid, String name, String address, long now) {
        remember(name);
        return database.submit(c -> {
            DatabaseManager.update(c, "INSERT INTO players(uuid,name,name_lower,first_join,last_join,sessions) "
                            + "VALUES(?,?,?,?,?,1) ON CONFLICT(uuid) DO UPDATE SET name=excluded.name,"
                            + "name_lower=excluded.name_lower,last_join=excluded.last_join,sessions=sessions+1",
                    uuid.toString(), name, name.toLowerCase(Locale.ROOT), now, now);
            alts.record(c, uuid, address, now);
            DatabaseManager.update(c, "INSERT INTO sessions(uuid,start,ended) VALUES(?,?,?)", uuid.toString(), now, now);
            try (PreparedStatement s = DatabaseManager.prepare(c, "SELECT last_insert_rowid()");
                 ResultSet r = s.executeQuery()) {
                return r.next() ? r.getLong(1) : 0L;
            }
        });
    }

    public void flush(UUID uuid, CompletableFuture<Long> session, Map<Category, Long> observed,
                      long playedMillis, long now) {
        database.submit(c -> {
            // The join task runs earlier on the same thread, so the id is already available here.
            Long id = session.getNow(null);
            if (id != null) DatabaseManager.update(c, "UPDATE sessions SET ended=? WHERE id=?", now, id);
            // last_join is set once in join(); periodic flushes must only accumulate playtime.
            DatabaseManager.update(c, "UPDATE players SET playtime=playtime+? WHERE uuid=?",
                    Math.max(0L, playedMillis), uuid.toString());
            for (var entry : observed.entrySet()) {
                DatabaseManager.update(c, "INSERT INTO category_stats VALUES(?,?,?) ON CONFLICT(uuid,category) "
                                + "DO UPDATE SET observations=observations+excluded.observations",
                        uuid.toString(), entry.getKey().name(), entry.getValue());
            }
            return null;
        });
    }

    public void snapshot(UUID uuid) {
        database.submit(c -> {
            history.saveSnapshot(c, uuid, score(c, uuid, evidence.load(c, uuid)));
            return null;
        });
    }

    public CompletableFuture<Optional<UUID>> findByName(String name) {
        return database.submit(c -> {
            try (PreparedStatement s = DatabaseManager.prepare(c,
                    "SELECT uuid FROM players WHERE name_lower=? ORDER BY last_join DESC LIMIT 1",
                    name.toLowerCase(Locale.ROOT));
                 ResultSet r = s.executeQuery()) {
                return r.next() ? Optional.of(UUID.fromString(r.getString(1))) : Optional.empty();
            }
        });
    }

    public CompletableFuture<Optional<ProfileData>> load(UUID uuid) {
        CompletableFuture<Optional<ProfileData>> existing = inFlightLoads.get(uuid);
        if (existing != null) return existing;

        CompletableFuture<Optional<ProfileData>> created = database.submit(c -> {
            ProfileData.Profile profile;
            try (PreparedStatement s = DatabaseManager.prepare(c,
                    "SELECT name,first_join,last_join,playtime,sessions FROM players WHERE uuid=?", uuid.toString());
                 ResultSet r = s.executeQuery()) {
                if (!r.next()) return Optional.empty();
                profile = new ProfileData.Profile(uuid, r.getString(1), r.getLong(2), r.getLong(3), r.getLong(4),
                        r.getInt(5));
            }
            List<Evidence> list = evidence.load(c, uuid);
            return Optional.of(new ProfileData(profile, score(c, uuid, list), list, history.sessions(c, uuid),
                    history.snapshots(c, uuid), alts.links(c, uuid), reports.list(uuid)));
        });

        CompletableFuture<Optional<ProfileData>> raced = inFlightLoads.putIfAbsent(uuid, created);
        if (raced != null) return raced;
        // Register after insertion so even an immediately rejected/completed future is removed safely.
        created.whenComplete((value, error) -> inFlightLoads.remove(uuid, created));
        return created;
    }

    private CheatSuspicionScore score(Connection c, UUID uuid, List<Evidence> list) throws SQLException {
        Map<Category, Long> observations = new EnumMap<>(Category.class);
        try (PreparedStatement s = DatabaseManager.prepare(c,
                "SELECT category,observations FROM category_stats WHERE uuid=?", uuid.toString());
             ResultSet r = s.executeQuery()) {
            while (r.next()) observations.put(Category.valueOf(r.getString(1)), r.getLong(2));
        }
        return scores.calculate(list, observations, System.currentTimeMillis());
    }
}