package pl.code321.playercheatsstats.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.ai.AIAnalyzer;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.detection.DetectionEngine;
import pl.code321.playercheatsstats.model.Evidence;
import pl.code321.playercheatsstats.model.ProfileData;
import pl.code321.playercheatsstats.replay.ReplayManager;
import pl.code321.playercheatsstats.player.PlayerManager;
import pl.code321.playercheatsstats.report.ReportManager;

import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public class GuiManager implements Listener {
    public static final String PERMISSION = "playercheatsstats.view";

    private final JavaPlugin plugin;
    private final ConfigurationManager config;
    private final PlayerManager players;
    private final DetectionEngine engine;
    private final ReportManager reports;
    private final ReplayManager replays;
    private final AIAnalyzer ai = new AIAnalyzer();
    private final PageRenderer renderer;
    /** Prevents several admins opening the same profile from flushing it repeatedly in one second. */
    private final Map<UUID, Long> lastRefreshFlush = new HashMap<>();

    public GuiManager(JavaPlugin plugin, ConfigurationManager config, PlayerManager players,
                      DetectionEngine engine, ReportManager reports, ReplayManager replays) {
        this.plugin = plugin;
        this.config = config;
        this.players = players;
        this.engine = engine;
        this.reports = reports;
        this.replays = replays;
        this.renderer = new PageRenderer(this, config);
        int refreshSeconds = config.main().getInt("gui.auto-refresh-seconds", 2);
        long ticks = refreshSeconds <= 0 ? 0 : Math.max(1, Math.min(60, refreshSeconds)) * 20L;
        if (ticks > 0) {
            Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                for (Player viewer : Bukkit.getOnlinePlayers()) {
                    if (viewer.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu menu) {
                        refresh(viewer, menu);
                    }
                }
            }, ticks, ticks);
        }
    }

    public void open(Player viewer, UUID target) {
        load(viewer, target, data -> {
            Menu menu = new Menu(target, data);
            renderer.render(menu);
            viewer.openInventory(menu.inventory);
        });
    }

    private void load(Player viewer, UUID target, Consumer<ProfileData> then) {
        flushForRefresh(target);
        players.load(target).whenComplete((data, error) -> sync(() -> {
            if (!viewer.isOnline() || !viewer.hasPermission(PERMISSION)) return;
            if (error != null || data.isEmpty()) config.send(viewer, "error");
            else then.accept(data.get());
        }));
    }

    private void flushForRefresh(UUID target) {
        long now = System.currentTimeMillis();
        Long last = lastRefreshFlush.get(target);
        if (last == null || now - last >= 1000L) {
            lastRefreshFlush.put(target, now);
            engine.flush(target);
        }
        if (lastRefreshFlush.size() > 2048) {
            lastRefreshFlush.entrySet().removeIf(entry -> now - entry.getValue() > 60_000L);
        }
    }

    private void sync(Runnable task) {
        if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, task);
    }

    void refresh(Player viewer, Menu menu) {
        if (menu.busy) return;
        menu.busy = true;
        flushForRefresh(menu.target);
        players.load(menu.target).whenComplete((data, error) -> sync(() -> {
            menu.busy = false;
            // The viewer may have closed or replaced this panel while the data was loading.
            if (error != null || data.isEmpty() || !viewer.isOnline() || !viewer.hasPermission(PERMISSION)
                    || viewer.getOpenInventory().getTopInventory().getHolder(false) != menu) return;
            menu.data = data.get();
            renderer.render(menu);
        }));
    }

    void show(Menu menu, Menu.View view, boolean remember) {
        if (remember && view.tab() != menu.view.tab()) {
            menu.back.push(menu.view);
            if (menu.back.size() > 20) menu.back.removeLast();
        }
        boolean newTitle = view.tab() != menu.view.tab();
        menu.view = view;
        renderer.render(menu);
        if (newTitle) {
            sync(() -> menu.inventory.getViewers().stream().toList().forEach(v -> {
                if (v.getOpenInventory().getTopInventory() == menu.inventory) {
                    v.getOpenInventory().setTitle(renderer.title(menu));
                }
            }));
        }
    }

    /** Inventory changes are not allowed during a click event, so closing waits one tick. */
    void close(Menu menu) {
        sync(() -> menu.inventory.getViewers().stream().toList().forEach(v -> v.closeInventory()));
    }

    void analyze(Menu menu, Evidence evidence) {
        var viewers = menu.inventory.getViewers().stream()
                .filter(Player.class::isInstance).map(Player.class::cast).toList();
        if (viewers.isEmpty()) return;
        Player viewer = viewers.getFirst();
        if (!viewer.isOnline() || !viewer.hasPermission(PERMISSION)) return;
        viewer.sendMessage("§6[PCS AI] §fAnalizuję klip powiązany z wykryciem " + evidence.type() + "...");
        replays.loadNearestClip(evidence.uuid(), evidence.time()).whenComplete((clip, error) -> sync(() -> {
            if (!viewer.isOnline() || !viewer.hasPermission(PERMISSION)) return;
            if (error != null) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "PCS AI replay analysis failed", error);
                viewer.sendMessage("§c[PCS AI] Nie udało się odczytać klipu.");
                return;
            }
            if (clip == null || clip.isEmpty()) {
                viewer.sendMessage("§e[PCS AI] Nie znaleziono klipu powiązanego z tym wykryciem.");
                viewer.sendMessage("§7Replay musi być włączony i mieć zapisany klip dla tego wykrycia.");
                return;
            }
            var replay = clip.get();
            AIAnalyzer.Analysis analysis = ai.analyzeReplay(replay);
            viewer.sendMessage("§6[PCS AI] §fKlip: §e" + replay.detectionType()
                    + " §7| próbki ruchu: " + replay.frames().size()
                    + " | zdarzenia: " + analysis.eventsAnalyzed());
            for (AIAnalyzer.Finding finding : analysis.findings()) {
                viewer.sendMessage("§b" + finding.patternId() + " §7— " + finding.status()
                        + " §f(" + finding.signalStrength() + "/100)");
                for (String reason : finding.reasons()) viewer.sendMessage("§8• " + reason);
            }
            viewer.sendMessage("§cPCS AI ocenia sygnały, nie wydaje automatycznych banów i nie dowodzi używania cheata.");
        }));
    }

    void report(Menu menu) {
        var viewers = menu.inventory.getViewers().stream().toList();
        if (viewers.isEmpty() || !(viewers.getFirst() instanceof Player viewer)) return;
        if (!viewer.isOnline() || !viewer.hasPermission(PERMISSION)) return;
        reports.generate(menu.data).whenComplete((name, error) -> sync(() -> {
            // The report may finish after the administrator has closed the panel or disconnected.
            if (!viewer.isOnline() || !viewer.hasPermission(PERMISSION)) return;
            if (error != null) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Report failed", error);
                config.send(viewer, "report-failed");
            } else {
                config.send(viewer, "report-saved", name);
                if (viewer.getOpenInventory().getTopInventory().getHolder(false) == menu) {
                    refresh(viewer, menu);
                }
            }
        }));
    }

    public void closeAll() {
        lastRefreshFlush.clear();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) viewer.closeInventory();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player viewer)) return;
        if (!viewer.hasPermission(PERMISSION)) {
            close(menu);
            return;
        }
        if (event.getClickedInventory() != menu.inventory || event.getRawSlot() < 0
                || event.getRawSlot() >= menu.inventory.getSize()) return;
        var action = menu.actions.get(event.getSlot());
        long now = System.currentTimeMillis();
        if (action == null || now - menu.lastClick < 150) return;
        menu.lastClick = now;
        action.accept(event.getClick());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Menu) event.setCancelled(true);
    }
}