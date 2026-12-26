package pl.code321.playercheatsstats.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.anticheat.AnticheatManager;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.gui.GuiManager;
import pl.code321.playercheatsstats.player.PlayerManager;

import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

public class PcsCommand implements TabExecutor {
    private final JavaPlugin plugin;
    private final ConfigurationManager config;
    private final PlayerManager players;
    private final GuiManager gui;
    private final AnticheatManager anticheat;

    public PcsCommand(JavaPlugin plugin, ConfigurationManager config, PlayerManager players,
                      GuiManager gui, AnticheatManager anticheat) {
        this.plugin = plugin;
        this.config = config;
        this.players = players;
        this.gui = gui;
        this.anticheat = anticheat;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 2 && isAnticheatSubcommand(args[0])) {
            if (!sender.hasPermission("playercheatsstats.anticheat")) {
                config.send(sender, "no-permission");
            } else if (args[1].equalsIgnoreCase("status")) {
                sender.sendMessage("PlayerCHEATSStats AntiCheat: " + (anticheat.isEnabled() ? "ON" : "OFF"));
            } else if (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off")) {
                boolean enabled = args[1].equalsIgnoreCase("on");
                if (anticheat.setEnabled(enabled)) {
                    config.send(sender, enabled ? "anticheat-enabled" : "anticheat-disabled");
                    if (enabled) Bukkit.getOnlinePlayers().forEach(player ->
                            anticheat.evaluate(players, player.getUniqueId()));
                } else {
                    config.send(sender, "anticheat-save-error");
                }
            } else {
                config.send(sender, "anticheat-usage");
            }
            return true;
        }

        if (!sender.hasPermission(GuiManager.PERMISSION)) {
            config.send(sender, "no-permission");
            return true;
        }
        if (!(sender instanceof Player viewer)) {
            config.send(sender, "only-player");
            return true;
        }
        if (args.length != 1) {
            config.send(sender, "usage");
            return true;
        }
        if (!args[0].matches("\\.?[A-Za-z0-9_]{1,16}")) {
            config.send(sender, "invalid-name");
            return true;
        }

        config.send(viewer, "loading");
        players.findByName(args[0]).whenComplete((uuid, error) -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!viewer.isOnline()) return;
                if (error != null) config.send(viewer, "error");
                else if (uuid.isEmpty()) config.send(viewer, "no-data", args[0]);
                else gui.open(viewer, uuid.get());
            });
        });
        return true;
    }

    private static boolean isAnticheatSubcommand(String value) {
        return value.equalsIgnoreCase("anticheat") || value.equalsIgnoreCase("antycheat");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            if (sender.hasPermission("playercheatsstats.anticheat")
                    && ("anticheat".startsWith(args[0].toLowerCase(Locale.ROOT))
                    || "antycheat".startsWith(args[0].toLowerCase(Locale.ROOT)))) {
                return List.of("anticheat", "antycheat");
            }
            if (!sender.hasPermission(GuiManager.PERMISSION)) return List.of();
            String prefix = args[0].toLowerCase(Locale.ROOT);
            var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Player player : Bukkit.getOnlinePlayers()) names.add(player.getName());
            names.addAll(players.knownNames());
            return names.stream().filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .limit(50).toList();
        }
        if (args.length == 2 && isAnticheatSubcommand(args[0])
                && sender.hasPermission("playercheatsstats.anticheat")) {
            return List.of("on", "off", "status").stream()
                    .filter(value -> value.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
