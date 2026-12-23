package pl.code321.playercheatsstats.database;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void createsSchemaAndPassesIntegrityCheck() throws Exception {
        File databaseFile = temporaryDirectory.resolve("data.db").toFile();
        DatabaseManager database = new DatabaseManager(databaseFile, 1000, Logger.getLogger("DatabaseManagerTest"));
        try {
            assertEquals("ok", database.integrityCheck().get(5, TimeUnit.SECONDS));
            String diagnostics = database.diagnostics().get(5, TimeUnit.SECONDS);
            assertTrue(diagnostics.contains("schema=2"));
            assertTrue(database.optimize().get(5, TimeUnit.SECONDS) == null);
            assertTrue(database.checkpoint().get(5, TimeUnit.SECONDS).contains("checkpointed="));
            int version = database.submit(connection -> {
                try (Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery("PRAGMA user_version")) {
                    assertTrue(result.next());
                    return result.getInt(1);
                }
            }).get(5, TimeUnit.SECONDS);
            assertTrue(version >= 2);
        } finally {
            database.close();
        }
    }

    @Test
    void createsConsistentBackupAndKeepsDatabaseReadable() throws Exception {
        File databaseFile = temporaryDirectory.resolve("data.db").toFile();
        File backups = temporaryDirectory.resolve("backups").toFile();
        DatabaseManager database = new DatabaseManager(databaseFile, 1000, Logger.getLogger("DatabaseManagerTest"));
        try {
            database.submit(connection -> {
                DatabaseManager.update(connection,
                        "INSERT INTO players(uuid,name,name_lower,first_join,last_join,sessions) VALUES(?,?,?,?,?,1)",
                        "00000000-0000-0000-0000-000000000001", "TestPlayer", "testplayer", 1L, 1L);
                return null;
            }).get(5, TimeUnit.SECONDS);

            File backup = database.backup(backups, 3).get(10, TimeUnit.SECONDS);
            assertTrue(backup.isFile());
            assertTrue(backup.length() > 0);
            assertEquals("ok", database.integrityCheck().get(5, TimeUnit.SECONDS));
            File secondBackup = database.backup(backups, 3).get(10, TimeUnit.SECONDS);
            assertNotEquals(backup.getName(), secondBackup.getName());
            assertTrue(secondBackup.isFile());
        } finally {
            database.close();
        }
    }
}