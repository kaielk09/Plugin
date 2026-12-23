package pl.code321.playercheatsstats.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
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

    public PcsCommand(JavaPlugin plugin, ConfigurationManager config, PlayerManager players, GuiManager gui) {
        this.plugin = plugin;
        this.config = config;
        this.players = players;
        this.gui = gui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(GuiManager.PERMISSION)) {
            config.send(sender, "no-permission");
        } else if (!(sender instanceof Player viewer)) {
            config.send(sender, "only-player");
        } else if (args.length != 1) {
            config.send(sender, "usage");
        } else if (!args[0].matches("\\.?[A-Za-z0-9_]{1,16}")) {
            config.send(sender, "invalid-name");
        } else {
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
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !sender.hasPermission(GuiManager.PERMISSION)) return List.of();
        String prefix = args[0].toLowerCase(Locale.ROOT);
        var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Player player : Bukkit.getOnlinePlayers()) names.add(player.getName());
        names.addAll(players.knownNames());
        return names.stream().map(Object::toString)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).limit(50).toList();
    }
}