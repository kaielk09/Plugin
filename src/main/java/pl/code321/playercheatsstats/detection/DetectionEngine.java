package pl.code321.playercheatsstats.detection;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pl.code321.playercheatsstats.ai.AIAnalyzer;
import pl.code321.playercheatsstats.anticheat.AnticheatManager;
import pl.code321.playercheatsstats.baseline.BaselineManager;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.evidence.EvidenceManager;
import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.player.PlayerManager;
import pl.code321.playercheatsstats.replay.ReplayManager;

import java.util.*;

public class DetectionEngine {
    private final JavaPlugin plugin;
    private final ReplayManager replays;
    private final AnticheatManager anticheat;
    private final ConfigurationManager config;
    private final PlayerManager players;
    private final EvidenceManager evidence;
    private final ServerConditions conditions;
    private final Map<UUID, PlayerState> states = new HashMap<>();

    private final MovementAnalyzer movement;
    private final CombatAnalyzer combat;
    private final AimAnalyzer aim;
    private final InteractionAnalyzer interaction;
    private final PlacementPatternAnalyzer placement;
    private final MiningAnalyzer mining;
    private final BehaviorAnalyzer behavior;

    public DetectionEngine(JavaPlugin plugin, ConfigurationManager config, PlayerManager players,
                           EvidenceManager evidence, BaselineManager baselines, ReplayManager replays,
                           AnticheatManager anticheat) {
        this.plugin = plugin;
        this.replays = replays;
        this.anticheat = anticheat;
        this.config = config;
        this.players = players;
        this.evidence = evidence;
        this.conditions = new ServerConditions(config.analytics().getDouble("conditions.min-tps", 17),
                config.analytics().getInt("conditions.max-ping", 300),
                config.threshold("max-mspt-for-analysis", 60));
        movement = new MovementAnalyzer(this, config);
        combat = new CombatAnalyzer(this, config);
        aim = new AimAnalyzer(this);
        interaction = new InteractionAnalyzer(this, config);
        placement = new PlacementPatternAnalyzer(this);
        mining = new MiningAnalyzer(this);
        behavior = new BehaviorAnalyzer(plugin, this, config, baselines);

        long flushTicks = Math.max(5, config.database().getInt("flush-seconds", 30)) * 20L;
        long snapshotTicks = Math.max(1, config.database().getInt("snapshot-minutes", 5)) * 1200L;
        var scheduler = Bukkit.getScheduler();
        scheduler.runTaskTimer(plugin, () -> states.values().forEach(this::flush), flushTicks, flushTicks);
        scheduler.runTaskTimer(plugin, () -> states.keySet().forEach(players::snapshot), snapshotTicks, snapshotTicks);
        scheduler.runTaskTimer(plugin, () -> {
            for (PlayerState state : states.values()) {
                Player player = Bukkit.getPlayer(state.uuid);
                if (player != null) behavior.minute(player, state);
            }
            evidence.cleanupCooldowns(System.currentTimeMillis());
        }, 1200L, 1200L);
    }

    public void join(Player player) {
        anticheat.onJoin(player.getUniqueId());
        long now = System.currentTimeMillis();
        var address = player.getAddress();
        String ip = address == null || address.getAddress() == null ? null : address.getAddress().getHostAddress();
        PlayerState state = new PlayerState(player.getUniqueId(),
                players.join(player.getUniqueId(), player.getName(), ip, now), now);
        state.grace(5000);
        states.put(player.getUniqueId(), state);
    }

    public void quit(UUID uuid) {
        placement.quit(uuid);
        replays.quit(uuid);
        PlayerState state = states.remove(uuid);
        if (state == null) return;
        flush(state);
        players.snapshot(uuid);
    }

    public void shutdown() {
        new ArrayList<>(states.keySet()).forEach(this::quit);
    }

    public void flush(UUID uuid) {
        PlayerState state = states.get(uuid);
        if (state != null) flush(state);
    }

    private void flush(PlayerState state) {
        long now = System.currentTimeMillis();
        Map<Category, Long> observed = new EnumMap<>(Category.class);
        observed.putAll(state.observed);
        players.flush(state.uuid, state.session, observed, now - state.lastFlush, now);
        state.observed.clear();
        state.lastFlush = now;
    }

    PlayerState state(Player player) {
        return states.get(player.getUniqueId());
    }

    boolean isCurrent(Player player, PlayerState expected) {
        return player != null && expected != null && states.get(player.getUniqueId()) == expected;
    }

    boolean enabled(Category category) {
        return config.module(category);
    }

    void flag(Player player, PlayerState state, AnomalyType type, String details) {
        if (!enabled(type.category())) return;
        double factor = conditions.quality(player);
        if (factor <= 0) return;
        state.minuteDirty = true;
        UUID playerId = player.getUniqueId();
        long detectedAt = System.currentTimeMillis();
        String replayContext = details + "; " + conditions.describe(player);

        // Start the rolling replay capture immediately on the server thread. Do not
        // wait for SQLite: database latency must never decide whether evidence is saved.
        Runnable capture = () -> {
            if (plugin.isEnabled()) replays.capture(playerId, type.name(), replayContext, detectedAt);
        };
        if (Bukkit.isPrimaryThread()) capture.run();
        else Bukkit.getScheduler().runTask(plugin, capture);

        evidence.record(playerId, type, type.quality() * factor, replayContext, detectedAt)
                .thenAccept(accepted -> {
                    if (!Boolean.TRUE.equals(accepted) || !plugin.isEnabled()) return;
                    anticheat.evaluate(players, playerId);
                });
    }

    /**
     * Receives native Grim flags and stores them in the same evidence/replay pipeline
     * used by the PlayerCHEATSStats detection panel. This method never punishes.
     */
    public void recordGrimFlag(UUID uuid, String checkName, String stableKey,
                               boolean experimental, double violations, double setbackVL, String verbose) {
        Runnable store = () -> {
            if (!plugin.isEnabled()) return;
            long now = System.currentTimeMillis();
            AnomalyType type = classifyGrimCheck(checkName, stableKey);
            PlayerState playerState = states.get(uuid);
            if (playerState != null) {
                playerState.observe(type.category());
                playerState.minuteDirty = true;
            }
            String key = stableKey == null || stableKey.isBlank() ? checkName : stableKey;
            String context = "Silnik: Grim AC; wykrycie: " + grimCheckLabel(checkName)
                    + " (" + safe(key) + ")"
                    + (experimental ? "; kontrola eksperymentalna" : "")
                    + (verbose == null || verbose.isBlank() ? "" : "; szczegóły: " + verbose);
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                replays.capture(uuid, "GRIM_" + safe(key), context, now);
            }
            // When Grim itself reaches its configured setback threshold, this is a
            // confirmed repeated check signal. PCS may punish it immediately when ON.
            boolean grimThresholdReached = !experimental && Double.isFinite(setbackVL)
                    && violations > setbackVL;
            double quality = experimental ? 0.48 : (grimThresholdReached ? 0.99 : 0.82);
            evidence.record(uuid, type, key, quality, context, now)
                    .thenAccept(accepted -> {
                        if (Boolean.TRUE.equals(accepted) && plugin.isEnabled()) {
                            anticheat.evaluate(players, uuid);
                        }
                    });
        };
        if (Bukkit.isPrimaryThread()) store.run();
        else Bukkit.getScheduler().runTask(plugin, store);
    }

    private static AnomalyType classifyGrimCheck(String checkName, String stableKey) {
        String value = (safe(checkName) + " " + safe(stableKey)).toLowerCase(Locale.ROOT);
        if (containsAny(value, "reach", "hitbox", "killaura", "attack", "combat",
                "interacttarget", "interactcursor", "faststab", "selfinteract")) {
            return AnomalyType.GRIM_COMBAT;
        }
        if (value.contains("aim")) return AnomalyType.GRIM_AIM;
        if (containsAny(value, "fastbreak", "break", "mining", "dig")) return AnomalyType.GRIM_MINING;
        if (containsAny(value, "place", "scaffold", "inventory", "interact")) return AnomalyType.GRIM_INTERACTION;
        if (containsAny(value, "movement", "speed", "fly", "flight", "elytra", "timer",
                "ground", "fall", "vehicle", "velocity", "sprint", "slow", "phase",
                "step", "knockback", "prediction", "wall")) {
            return AnomalyType.GRIM_MOVEMENT;
        }
        return AnomalyType.GRIM_MISC;
    }

    private static String grimCheckLabel(String checkName) {
        String value = safe(checkName).toLowerCase(Locale.ROOT);
        if (containsAny(value, "nofall", "groundspoof")) return "Nieprawidłowa reakcja na upadek";
        if (containsAny(value, "reach", "hitbox", "interacttarget")) return "Nieprawidłowy zasięg lub hitbox ataku";
        if (containsAny(value, "killaura", "faststab", "multitarget")) return "Podejrzany wzorzec ataków";
        if (containsAny(value, "aim", "rotation")) return "Nienaturalny ruch celownika";
        if (containsAny(value, "flight", "flying", "vehicle", "elytra")) return "Nieprawidłowy ruch lub lot";
        if (containsAny(value, "speed", "timer", "noslow", "prediction")) return "Nieprawidłowa prędkość lub fizyka ruchu";
        if (containsAny(value, "fastbreak", "break", "dig")) return "Nieprawidłowe niszczenie bloków";
        if (containsAny(value, "scaffold", "place")) return "Podejrzane stawianie bloków";
        if (containsAny(value, "badpackets", "packet", "transaction", "post")) return "Nieprawidłowa kolejność pakietów";
        if (containsAny(value, "inventory", "interact")) return "Nieprawidłowa interakcja";
        return "Podejrzane zachowanie klienta";
    }

    private static boolean containsAny(String value, String... fragments) {
        for (String fragment : fragments) if (value.contains(fragment)) return true;
        return false;
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "unknown" : value.replace(';', ',').replaceAll("[\\r\\n]", " ");
    }

    public void recordAiEvent(Player player, AIAnalyzer.EventType type, long timestamp) {
        if (player != null) replays.recordAiEvent(player.getUniqueId(), type, timestamp);
    }

    /** Called on the server thread after the packet adapter rejects an impossible position. */
    public void invalidMovementPacket(Player player, double x, double y, double z) {
        PlayerState state = state(player);
        if (state == null || !enabled(Category.MOVEMENT)) return;
        state.observe(Category.MOVEMENT);
        flag(player, state, AnomalyType.INVALID_MOVEMENT_PACKET,
                "Cancelled impossible movement coordinates from client packet: "
                        + x + ", " + y + ", " + z);
    }

    /** Called on the server thread after the packet adapter rejects an impossible rotation. */
    public void invalidRotationPacket(Player player, float yaw, float pitch) {
        PlayerState state = state(player);
        if (state == null || !enabled(Category.MOVEMENT)) return;
        state.observe(Category.MOVEMENT);
        flag(player, state, AnomalyType.INVALID_ROTATION_PACKET,
                "Cancelled impossible client rotation: yaw=" + yaw + ", pitch=" + pitch);
    }

    /** Called on the server thread after a sustained packet-rate anomaly. */
    public void packetRateBurst(Player player, int packetsPerSecond) {
        PlayerState state = state(player);
        if (state == null || !enabled(Category.MOVEMENT)) return;
        state.observe(Category.MOVEMENT);
        flag(player, state, AnomalyType.PACKET_RATE_BURST,
                "Sustained client movement packet rate: " + packetsPerSecond
                        + " packets/s across multiple one-second windows; partial Timer signal only");
    }

    public MovementAnalyzer movement() { return movement; }
    public CombatAnalyzer combat() { return combat; }
    public AimAnalyzer aim() { return aim; }
    public InteractionAnalyzer interaction() { return interaction; }
    public MiningAnalyzer mining() { return mining; }
    public PlacementPatternAnalyzer placement() { return placement; }
}