package pl.code321.playercheatsstats.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.score.ScoreSettings;

import java.io.File;

public class ConfigurationManager {
    private final FileConfiguration main;
    private final FileConfiguration analytics;
    private final FileConfiguration database;
    private final FileConfiguration privacy;
    private final FileConfiguration messages;
    private final String language;

    public ConfigurationManager(JavaPlugin plugin) {
        main = load(plugin, "config.yml");
        analytics = load(plugin, "analytics.yml");
        database = load(plugin, "database.yml");
        privacy = load(plugin, "privacy.yml");
        messages = load(plugin, "messages.yml");
        language = "en".equalsIgnoreCase(main.getString("language")) ? "en" : "pl";
    }

    private static FileConfiguration load(JavaPlugin plugin, String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.exists()) plugin.saveResource(name, false);
        return YamlConfiguration.loadConfiguration(file);
    }

    public String text(String key, Object... args) {
        String value = messages.getString(language + "." + key, key);
        for (int i = 0; i < args.length; i++) value = value.replace("{" + i + "}", String.valueOf(args[i]));
        return value;
    }

    public static Component color(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    public void send(CommandSender sender, String key, Object... args) {
        sender.sendMessage(color(text(key, args)));
    }

    public FileConfiguration main() {
        return main;
    }

    public FileConfiguration analytics() {
        return analytics;
    }

    public FileConfiguration database() {
        return database;
    }

    public FileConfiguration privacy() {
        return privacy;
    }

    public boolean module(Category category) {
        return analytics.getBoolean("modules." + category.name().toLowerCase(java.util.Locale.ROOT), true);
    }

    public double threshold(String key, double fallback) {
        return analytics.getDouble("thresholds." + key, fallback);
    }

    public int[] levels() {
        var list = analytics.getIntegerList("levels");
        return list.size() == 4 ? list.stream().mapToInt(Integer::intValue).toArray() : new int[]{20, 40, 60, 80};
    }

    public ScoreSettings scoreSettings() {
        return new ScoreSettings(
                Math.max(0.1, analytics.getDouble("score.half-life-days", 7)),
                Math.max(0.5, analytics.getDouble("score.saturation", 3)),
                Math.min(0.95, Math.max(0, analytics.getDouble("score.repeat-factor", 0.75))),
                Math.max(1, analytics.getDouble("score.confidence-observations", 300)));
    }
}