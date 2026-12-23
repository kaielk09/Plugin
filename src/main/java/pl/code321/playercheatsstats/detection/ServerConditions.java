package pl.code321.playercheatsstats.detection;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class ServerConditions {
    private final double minTps;
    private final int maxPing;
    private final double maxMspt;

    public ServerConditions(double minTps, int maxPing) {
        this(minTps, maxPing, 60.0);
    }

    public ServerConditions(double minTps, int maxPing, double maxMspt) {
        this.minTps = Math.max(1.0, Math.min(20.0, minTps));
        this.maxPing = Math.max(50, maxPing);
        this.maxMspt = Math.max(20.0, Math.min(200.0, maxMspt));
    }

    /** 0 means the measurement is unusable; otherwise a multiplier for measurement quality. */
    public double quality(Player player) {
        return quality(Bukkit.getTPS()[0], Bukkit.getAverageTickTime(), player.getPing());
    }

    public double quality(double tps, double mspt, int ping) {
        if (!Double.isFinite(tps) || !Double.isFinite(mspt) || ping < 0
                || tps < minTps || mspt > maxMspt || ping > maxPing) return 0;
        double quality = 1;
        if (tps < 19 || mspt > maxMspt * 0.75) quality *= 0.7;
        if (ping > 150) quality *= 0.6;
        else if (ping > 80) quality *= 0.85;
        return quality;
    }

    public String describe(Player player) {
        return String.format(java.util.Locale.ROOT, "Ping: %d ms; TPS: %.1f; czas ticka: %.1f ms",
                player.getPing(), Bukkit.getTPS()[0], Bukkit.getAverageTickTime());
    }
}
