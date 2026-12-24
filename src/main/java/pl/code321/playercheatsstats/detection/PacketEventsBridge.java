package pl.code321.playercheatsstats.detection;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Isolated optional integration. This class is reflectively loaded only when
 * PacketEvents is installed and enabled on the server.
 */
public final class PacketEventsBridge {
    private final JavaPlugin plugin;
    private final DetectionEngine engine;
    private PacketRateListener listener;
    private PacketListenerCommon registration;

    public PacketEventsBridge(JavaPlugin plugin, DetectionEngine engine) {
        this.plugin = plugin;
        this.engine = engine;
    }

    public void start() {
        if (listener != null) return;
        PacketRateListener created = new PacketRateListener(plugin, engine);
        PacketListenerCommon handle = PacketEvents.getAPI().getEventManager()
                .registerListener(created, PacketListenerPriority.MONITOR);
        try {
            Bukkit.getPluginManager().registerEvents(created, plugin);
            listener = created;
            registration = handle;
        } catch (RuntimeException exception) {
            PacketEvents.getAPI().getEventManager().unregisterListener(handle);
            throw exception;
        }
    }

    public void close() {
        PacketRateListener current = listener;
        PacketListenerCommon handle = registration;
        listener = null;
        registration = null;
        if (current != null) HandlerList.unregisterAll(current);
        if (handle != null && Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            PacketEvents.getAPI().getEventManager().unregisterListener(handle);
        }
    }
}
