package pl.code321.playercheatsstats.alt;

import pl.code321.playercheatsstats.database.DatabaseManager;
import pl.code321.playercheatsstats.model.ProfileData;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/** Link analysis is informational only and never feeds the suspicion score. */
public class AltAccountManager {
    private final boolean enabled;
    private byte[] salt;

    public AltAccountManager(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    public void record(Connection c, UUID uuid, String address, long now) throws SQLException {
        if (!enabled || address == null) return;
        String hash = hash(c, address);
        DatabaseManager.update(c, "INSERT INTO ip_hashes VALUES(?,?,?,?) "
                + "ON CONFLICT(uuid,hash) DO UPDATE SET last_seen=excluded.last_seen", uuid.toString(), hash, now, now);
    }

    private String hash(Connection c, String address) throws SQLException {
        if (salt == null) {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            DatabaseManager.update(c, "INSERT OR IGNORE INTO settings VALUES('ip_salt',?)",
                    HexFormat.of().formatHex(random));
            try (PreparedStatement s = DatabaseManager.prepare(c, "SELECT v FROM settings WHERE k='ip_salt'");
                 ResultSet r = s.executeQuery()) {
                r.next();
                salt = HexFormat.of().parseHex(r.getString(1));
            }
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(salt, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(address.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<ProfileData.AltLink> links(Connection c, UUID uuid) throws SQLException {
        List<ProfileData.AltLink> result = new ArrayList<>();
        if (!enabled) return result;
        String sql = "SELECT p.uuid,p.name,p.first_join,p.last_join,COUNT(*),"
                + "MIN((SELECT COUNT(*) FROM ip_hashes x WHERE x.hash=a.hash)),"
                + "(SELECT COALESCE(SUM(MAX(0,MIN(s1.ended,s2.ended)-MAX(s1.start,s2.start))),0) "
                + " FROM sessions s1 JOIN sessions s2 ON s1.uuid=a.uuid AND s2.uuid=b.uuid) "
                + "FROM ip_hashes a JOIN ip_hashes b ON a.hash=b.hash AND a.uuid<>b.uuid "
                + "JOIN players p ON p.uuid=b.uuid WHERE a.uuid=? GROUP BY b.uuid LIMIT 100";
        try (PreparedStatement s = DatabaseManager.prepare(c, sql, uuid.toString()); ResultSet r = s.executeQuery()) {
            while (r.next()) {
                int shared = r.getInt(5);
                int network = r.getInt(6);
                long overlap = r.getLong(7);
                result.add(new ProfileData.AltLink(UUID.fromString(r.getString(1)), r.getString(2), r.getLong(3),
                        r.getLong(4), shared, network, overlap, confidence(shared, network, overlap)));
            }
        }
        result.sort(Comparator.comparingInt(ProfileData.AltLink::confidence).reversed());
        return result;
    }

    public static int confidence(int sharedHashes, int accountsOnNetwork, long overlapMillis) {
        if (accountsOnNetwork > 5) return 10;
        int value = 25 + Math.min(20, (sharedHashes - 1) * 10);
        // Playing at the same time suggests two different people.
        value += overlapMillis > 600_000 ? -15 : 15;
        return Math.max(5, Math.min(60, value));
    }
}