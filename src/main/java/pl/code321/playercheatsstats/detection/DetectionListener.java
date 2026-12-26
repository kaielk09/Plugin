package pl.code321.playercheatsstats.detection;

import pl.code321.playercheatsstats.ai.AIAnalyzer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.VehicleExitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.Material;

public class DetectionListener implements Listener {
    private final DetectionEngine engine;

    public DetectionListener(DetectionEngine engine) {
        this.engine = engine;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        engine.join(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        engine.quit(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event instanceof PlayerTeleportEvent) return;
        Player player = event.getPlayer();
        var from = event.getFrom();
        var to = event.getTo();
        engine.aim().rotate(player, from, to);
        if (engine.movement().move(player, from, to)) {
            event.setCancelled(true);
            return;
        }
        PlayerState state = engine.state(player);
        if (state != null && state.minuteViews.size() < 8) {
            state.minuteViews.add(BehaviorAnalyzer.view(to.getYaw(), to.getPitch()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.PLAYER_TELEPORT, System.currentTimeMillis());
        engine.movement().exempt(event.getPlayer(), 3000);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVelocity(PlayerVelocityEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.PLAYER_VELOCITY, System.currentTimeMillis());
        engine.movement().exempt(event.getPlayer(), 2000 + (long) (event.getVelocity().length() * 1500));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamaged(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            engine.recordAiEvent(player, AIAnalyzer.EventType.DAMAGE_RECEIVED, System.currentTimeMillis());
            engine.movement().exempt(player, 2000);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.PLAYER_RESPAWN, System.currentTimeMillis());
        engine.movement().exempt(event.getPlayer(), 3000);
    }

    @EventHandler
    public void onGameMode(PlayerGameModeChangeEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.GAME_MODE_CHANGE, System.currentTimeMillis());
        engine.movement().exempt(event.getPlayer(), 3000);
    }

    @EventHandler
    public void onFlight(PlayerToggleFlightEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.FLIGHT_TOGGLE, System.currentTimeMillis());
        engine.movement().exempt(event.getPlayer(), 3000);
    }

    @EventHandler
    public void onGlide(EntityToggleGlideEvent event) {
        if (event.getEntity() instanceof Player player) {
            engine.recordAiEvent(player, AIAnalyzer.EventType.GLIDE_TOGGLE, System.currentTimeMillis());
            engine.movement().exempt(player, 4000);
        }
    }

    @EventHandler
    public void onRiptide(PlayerRiptideEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.RIPTIDE, System.currentTimeMillis());
        engine.movement().exempt(event.getPlayer(), 4000);
    }

    @EventHandler
    public void onVehicleExit(VehicleExitEvent event) {
        if (event.getExited() instanceof Player player) {
            engine.recordAiEvent(player, AIAnalyzer.EventType.VEHICLE_EXIT, System.currentTimeMillis());
            engine.movement().exempt(player, 2000);
        }
    }

    @EventHandler
    public void onProjectile(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player player
                && event.getEntity().getType().name().contains("WIND_CHARGE")) {
            engine.movement().exempt(player, 5000);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            engine.recordAiEvent(player, AIAnalyzer.EventType.ENTITY_ATTACK, System.currentTimeMillis());
            if (engine.combat().attack(player, event.getEntity())) event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSwing(PlayerAnimationEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.PLAYER_SWING, System.currentTimeMillis());
        engine.combat().swing(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSprintToggle(PlayerToggleSprintEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.SPRINT_TOGGLE, System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSneakToggle(PlayerToggleSneakEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.SNEAK_TOGGLE, System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHotbarChange(PlayerItemHeldEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.HOTBAR_SLOT_CHANGE, System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.useInteractedBlock() == Event.Result.DENY) return;
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.BLOCK_INTERACTION, System.currentTimeMillis());
            var block = event.getClickedBlock();
            engine.interaction().interact(event.getPlayer(), block);
            if (block != null && event.getItem() != null) {
                Material clicked = block.getType();
                if (event.getItem().getType() == Material.END_CRYSTAL
                        && (clicked == Material.OBSIDIAN || clicked == Material.BEDROCK)) {
                    engine.interaction().crystalUse(event.getPlayer());
                }
                if (clicked == Material.RESPAWN_ANCHOR) {
                    engine.interaction().anchorUse(event.getPlayer());
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTotemResurrect(EntityResurrectEvent event) {
        if (event.getEntity() instanceof Player player) engine.interaction().totemPop(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.MANUAL_OFFHAND_SWAP, System.currentTimeMillis());
        engine.interaction().totemSwap(event.getPlayer(), event.getOffHandItem().getType());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.BLOCK_PLACE, System.currentTimeMillis());
        engine.interaction().place(event.getPlayer());
        if (engine.placement().place(event.getPlayer(), event.getBlockPlaced())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDig(BlockDamageEvent event) {
        engine.mining().startDig(event.getPlayer(), event.getBlock(), event.getInstaBreak());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDigAbort(BlockDamageAbortEvent event) {
        engine.mining().stopDig(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        engine.recordAiEvent(event.getPlayer(), AIAnalyzer.EventType.BLOCK_BREAK, System.currentTimeMillis());
        if (engine.mining().breakBlock(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            engine.recordAiEvent(player, AIAnalyzer.EventType.INVENTORY_ACTION, System.currentTimeMillis());
            if (engine.interaction().inventoryClick(player)) {
                event.setCancelled(true);
                return;
            }
            if (event.getClick() == org.bukkit.event.inventory.ClickType.SWAP_OFFHAND) {
                engine.recordAiEvent(player, AIAnalyzer.EventType.MANUAL_OFFHAND_SWAP, System.currentTimeMillis());
                if (event.getCurrentItem() != null) {
                    engine.interaction().totemSwap(player, event.getCurrentItem().getType());
                }
            }
        }
    }
}