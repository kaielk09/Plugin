package ac.grim.grimac.platform.bukkit;

import ac.grim.grimac.GrimAPI;
import ac.grim.grimac.platform.api.Platform;
import ac.grim.grimac.platform.api.PlatformServer;
import ac.grim.grimac.platform.api.sender.Sender;
import ac.grim.grimac.platform.bukkit.sender.BukkitSenderFactory;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.Bukkit;

public class BukkitPlatformServer implements PlatformServer {

    private BukkitSenderFactory senderFactory() {
        return (BukkitSenderFactory) GrimAPI.INSTANCE.getSenderFactory();
    }

    @Override
    public String getPlatformImplementationString() {
        return Bukkit.getVersion();
    }

    /** Grim punishment commands are disabled; PCS owns all enforcement. */
    @Override
    public void dispatchCommand(Sender sender, String command) {
        // Intentionally no-op: the embedded detection engine must never execute commands.
    }

    @Override
    public Sender getConsoleSender() {
        return senderFactory().map(Bukkit.getConsoleSender());
    }

    @Override
    public void registerOutgoingPluginChannel(String name) {
        // Proxy alert integrations are intentionally not part of the embedded engine.
    }

    @Override
    public double getTPS() {
        if (GrimAPI.INSTANCE.getPlatform() == Platform.FOLIA) return Double.NaN;
        return SpigotReflectionUtil.getTPS();
    }
}
