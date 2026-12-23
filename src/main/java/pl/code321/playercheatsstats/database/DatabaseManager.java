package pl.code321.playercheatsstats.database;

import java.io.File;
import java.sql.*;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/** All SQL runs on one background thread, so reads always see earlier queued writes. */
public class DatabaseManager implements AutoCloseable {
    @FunctionalInterface
    public interface SqlTask<T> {
        T run(Connection connection) throws SQLException;
    }

    private static final String[][] MIGRATIONS = {{
            "CREATE TABLE settings(k TEXT PRIMARY KEY, v TEXT NOT NULL)",
            "CREATE TABLE players(uuid TEXT PRIMARY KEY, name TEXT NOT NULL, name_lower TEXT NOT NULL, "
                    + "first_join INTEGER NOT NULL, last_join INTEGER NOT NULL, playtime INTEGER NOT NULL DEFAULT 0, "
                    + "sessions INTEGER NOT NULL DEFAULT 0)",
            "CREATE INDEX idx_players_name ON players(name_lower)",
            "CREATE TABLE sessions(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL, "
                    + "start INTEGER NOT NULL, ended INTEGER NOT NULL)",
            "CREATE INDEX idx_sessions ON sessions(uuid, start)",
            "CREATE TABLE category_stats(uuid TEXT NOT NULL, category TEXT NOT NULL, observations INTEGER NOT NULL, "
                    + "PRIMARY KEY(uuid, category))",
            "CREATE TABLE evidence(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL, time INTEGER NOT NULL, "
                    + "category TEXT NOT NULL, type TEXT NOT NULL, severity REAL NOT NULL, quality REAL NOT NULL, "
                    + "context TEXT NOT NULL, impact REAL NOT NULL, fingerprint TEXT NOT NULL UNIQUE)",
            "CREATE INDEX idx_evidence ON evidence(uuid, time)",
            "CREATE TABLE score_history(uuid TEXT NOT NULL, time INTEGER NOT NULL, score INTEGER NOT NULL, "
                    + "confidence INTEGER NOT NULL, categories TEXT NOT NULL)",
            "CREATE INDEX idx_history ON score_history(uuid, time)",
            "CREATE TABLE observations(uuid TEXT NOT NULL, time INTEGER NOT NULL, metric TEXT NOT NULL, value REAL NOT NULL)",
            "CREATE INDEX idx_observations ON observations(uuid, time)",
            "CREATE TABLE baselines(uuid TEXT NOT NULL, metric TEXT NOT NULL, n INTEGER NOT NULL, mean REAL NOT NULL, "
                    + "m2 REAL NOT NULL, PRIMARY KEY(uuid, metric))",
            "CREATE TABLE ip_hashes(uuid TEXT NOT NULL, hash TEXT NOT NULL, first_seen INTEGER NOT NULL, "
                    + "last_seen INTEGER NOT NULL, PRIMARY KEY(uuid, hash))",
            "CREATE INDEX idx_ip ON ip_hashes(hash)"
    }};

    private final Logger logger;
    private final Connection connection;
    private final ThreadPoolExecutor executor;

    public DatabaseManager(File file, int queueSize, Logger logger) throws SQLException {
        this.logger = logger;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite driver is missing", e);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA synchronous=NORMAL");
            statement.execute("PRAGMA busy_timeout=5000");
        }
        migrate();
        executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(Math.max(100, queueSize)), r -> new Thread(r, "PCS-Database"));
    }

    private void migrate() throws SQLException {
        int version;
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("PRAGMA user_version")) {
            version = r.next() ? r.getInt(1) : 0;
        }
        for (int i = version; i < MIGRATIONS.length; i++) {
            final int next = i + 1;
            transaction(c -> {
                try (Statement s = c.createStatement()) {
                    for (String sql : MIGRATIONS[next - 1]) s.execute(sql);
                    s.execute("PRAGMA user_version=" + next);
                }
                return null;
            });
        }
    }

    private <T> T transaction(SqlTask<T> task) throws SQLException {
        connection.setAutoCommit(false);
        try {
            T result = task.run(connection);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    public <T> CompletableFuture<T> submit(SqlTask<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    future.complete(transaction(task));
                } catch (Throwable e) {
                    logger.log(Level.WARNING, "Database task failed", e);
                    future.completeExceptionally(e);
                }
            });
        } catch (RejectedExecutionException e) {
            logger.warning("Database queue is full or closed; a task was dropped.");
            future.completeExceptionally(e);
        }
        return future;
    }

    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = prepare(c, sql, args)) {
            return statement.executeUpdate();
        }
    }

    public static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement statement = c.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
        return statement;
    }

    @Override
    public void close() {
        executor.shutdown();
        boolean terminated = false;
        try {
            terminated = executor.awaitTermination(30, TimeUnit.SECONDS);
            if (!terminated) {
                logger.warning("Database queue is taking too long; requesting worker shutdown.");
                executor.shutdownNow();
                terminated = executor.awaitTermination(5, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            logger.warning("Interrupted while waiting for the database worker to stop.");
        }

        // The JDBC connection is shared with the worker. Never close it while a SQL task may still use it.
        if (!terminated && !executor.isTerminated()) {
            logger.severe("Database worker did not stop; leaving the connection open to avoid a concurrent-close race.");
            return;
        }
        try {
            connection.close();
        } catch (SQLException e) {
            logger.log(Level.WARNING, "Could not close the database", e);
        }
    }
}