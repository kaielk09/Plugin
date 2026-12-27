package ac.grim.grimac.platform.bukkit;

import ac.grim.grimac.GrimAPI;
import ac.grim.grimac.GrimExternalAPI;
import ac.grim.grimac.api.GrimAPIProvider;
import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.plugin.GrimPlugin;
import ac.grim.grimac.api.plugin.BasicGrimPlugin;
import ac.grim.grimac.internal.platform.bukkit.resolver.BukkitResolverRegistrar;
import ac.grim.grimac.manager.init.Initable;
import ac.grim.grimac.manager.init.start.ExemptOnlinePlayersOnReload;
import ac.grim.grimac.platform.api.Platform;
import ac.grim.grimac.platform.api.PlatformLoader;
import ac.grim.grimac.platform.api.PlatformServer;
import ac.grim.grimac.platform.api.command.CommandService;
import ac.grim.grimac.platform.api.manager.ItemResetHandler;
import ac.grim.grimac.platform.api.manager.MessagePlaceHolderManager;
import ac.grim.grimac.platform.api.manager.PermissionRegistrationManager;
import ac.grim.grimac.platform.api.manager.PlatformPluginManager;
import ac.grim.grimac.platform.api.player.PlatformPlayerFactory;
import ac.grim.grimac.platform.api.scheduler.PlatformScheduler;
import ac.grim.grimac.platform.api.sender.SenderFactory;
import ac.grim.grimac.platform.bukkit.initables.BukkitTickEndEvent;
import ac.grim.grimac.platform.bukkit.manager.BukkitItemResetHandler;
import ac.grim.grimac.platform.bukkit.manager.BukkitMessagePlaceHolderManager;
import ac.grim.grimac.platform.bukkit.manager.BukkitPermissionRegistrationManager;
import ac.grim.grimac.platform.bukkit.manager.BukkitPlatformPluginManager;
import ac.grim.grimac.platform.bukkit.player.BukkitPlatformPlayerFactory;
import ac.grim.grimac.platform.bukkit.scheduler.bukkit.BukkitPlatformScheduler;
import ac.grim.grimac.platform.bukkit.scheduler.folia.FoliaPlatformScheduler;
import ac.grim.grimac.platform.bukkit.sender.BukkitSenderFactory;
import ac.grim.grimac.utils.lazy.LazyHolder;
import com.github.retrooper.packetevents.PacketEventsAPI;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

/**
 * Embedded Grim platform adapter. Grim is hosted by PlayerCHEATSStats itself;
 * this is deliberately not a second Bukkit JavaPlugin and registers no Grim commands.
 */
public final class GrimACBukkitLoaderPlugin implements PlatformLoader {
    /** Host plugin used by Bukkit-only Grim adapters. */
    public static JavaPlugin LOADER;

    private final JavaPlugin hostPlugin;
    private final LazyHolder<PlatformScheduler> scheduler = LazyHolder.simple(this::createScheduler);
    private final LazyHolder<PacketEventsAPI<?>> packetEvents;
    private final LazyHolder<BukkitSenderFactory> senderFactory = LazyHolder.simple(BukkitSenderFactory::new);
    private final LazyHolder<ItemResetHandler> itemResetHandler = LazyHolder.simple(BukkitItemResetHandler::new);

    private final PlatformPlayerFactory platformPlayerFactory = new BukkitPlatformPlayerFactory();
    private final PlatformPluginManager pluginManager = new BukkitPlatformPluginManager();
    private final PlatformServer platformServer = new BukkitPlatformServer();
    private final MessagePlaceHolderManager messagePlaceHolderManager = new BukkitMessagePlaceHolderManager();
    private final BukkitPermissionRegistrationManager permissionManager = new BukkitPermissionRegistrationManager();
    private final GrimPlugin plugin;

    public GrimACBukkitLoaderPlugin(JavaPlugin hostPlugin) {
        this.hostPlugin = Objects.requireNonNull(hostPlugin, "hostPlugin");
        this.packetEvents = LazyHolder.simple(() -> SpigotPacketEventsBuilder.build(this.hostPlugin));
        LOADER = hostPlugin;
        BukkitResolverRegistrar registrar = new BukkitResolverRegistrar();
        registrar.registerAll(GrimAPI.INSTANCE.getExtensionManager());
        var description = hostPlugin.getDescription();
        this.plugin = new BasicGrimPlugin(
                hostPlugin.getLogger(),
                new java.io.File(hostPlugin.getDataFolder(), "grim-engine"),
                description.getVersion(),
                description.getDescription(),
                description.getAuthors()
        );
    }

    public void load() {
        Initable[] tasks = { new ExemptOnlinePlayersOnReload(), new BukkitTickEndEvent() };
        GrimAPI.INSTANCE.load(this, tasks);
    }

    public void start() {
        GrimAPI.INSTANCE.start();
    }

    public void stop() {
        GrimAPI.INSTANCE.stop();
    }

    @Override public PlatformScheduler getScheduler() { return scheduler.get(); }
    @Override public PlatformPlayerFactory getPlatformPlayerFactory() { return platformPlayerFactory; }
    @Override public PacketEventsAPI<?> getPacketEvents() { return packetEvents.get(); }
    @Override public ItemResetHandler getItemResetHandler() { return itemResetHandler.get(); }

    /** Grim's independent command tree is intentionally unavailable. */
    @Override public CommandService getCommandService() { return () -> {}; }

    @Override public SenderFactory<CommandSender> getSenderFactory() { return senderFactory.get(); }
    @Override public GrimPlugin getPlugin() { return plugin; }
    @Override public PlatformPluginManager getPluginManager() { return pluginManager; }
    @Override public PlatformServer getPlatformServer() { return platformServer; }
    @Override public MessagePlaceHolderManager getMessagePlaceHolderManager() { return messagePlaceHolderManager; }
    @Override public PermissionRegistrationManager getPermissionManager() { return permissionManager; }

    @Override
    public void registerAPIService() {
        GrimExternalAPI externalAPI = GrimAPI.INSTANCE.getExternalAPI();
        GrimAPIProvider.init(externalAPI);
        Bukkit.getServicesManager().register(GrimAbstractAPI.class, externalAPI, hostPlugin, ServicePriority.Normal);
    }

    private PlatformScheduler createScheduler() {
        return GrimAPI.INSTANCE.getPlatform() == Platform.FOLIA
                ? new FoliaPlatformScheduler()
                : new BukkitPlatformScheduler();
    }
}
