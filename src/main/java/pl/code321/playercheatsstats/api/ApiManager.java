package pl.code321.playercheatsstats.api;

import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.model.ProfileData;
import pl.code321.playercheatsstats.player.PlayerManager;

public class ApiManager {
    public ApiManager(JavaPlugin plugin, PlayerManager players) {
        PlayerCheatsStatsApi api = uuid -> players.load(uuid).thenApply(data -> data.map(ProfileData::score));
        plugin.getServer().getServicesManager()
                .register(PlayerCheatsStatsApi.class, api, plugin, ServicePriority.Normal);
    }
}