package pl.code321.playercheatsstats.replay;

import pl.code321.playercheatsstats.ai.AIAnalyzer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;

/**
 * Lightweight, dormant replay recorder.
 *
 * It records bounded movement snapshots and compact server event observations. It never
 * creates a video, entities, particles, packets or a live replay scene. Clips are compressed
 * and written away from the server thread; they are decoded only when a viewer requests them.
 */
public final class ReplayManager {
    private static final int MAGIC = ReplayClipReader.MAGIC;
    private static final int FORMAT_VERSION = ReplayClipReader.FORMAT_VERSION;

    private record Frame(long time, UUID world, double x, double y, double z,
                         float yaw, float pitch, double vx, double vy, double vz,
                         boolean onGround) {}

    private record Pending(UUID player, long eventTime, String type, String context) {}

    private final JavaPlugin plugin;
    private final boolean enabled;
    private final int sampleIntervalTicks;
    private final long historyMillis;
    private final long postRollMillis;
    private final int maxFrames;
    private final int maxClipsPerPlayer;
    private final long maxStorageBytes;
    private final long retentionMillis;
    private final Path directory;
    private final Map<UUID, Deque<Frame>> history = new HashMap<>();
    private final Map<UUID, Deque<AIAnalyzer.Event>> aiEvents = new HashMap<>();
    private final Map<UUID, Long> lastCapture = new HashMap<>();
    private final Map<UUID, List<Pending>> pending = new HashMap<>();
    private final ThreadPoolExecutor writer;

    public ReplayManager(JavaPlugin plugin) {
        this.plugin = plugin;
        var cfg = plugin.getConfig();
        this.enabled = cfg.getBoolean("replay.enabled", true);
        this.sampleIntervalTicks = Math.max(1, Math.min(20, cfg.getInt("replay.sample-interval-ticks", 2)));
        this.historyMillis = Math.max(5, cfg.getInt("replay.history-seconds", 20)) * 1000L;
        int configuredPostRoll = Math.max(0, Math.min(10, cfg.getInt("replay.post-roll-seconds", 0)));
        // Older defaults used a 3-second delay, which made clips appear missing in the GUI.
        // Migrate that old default to immediate persistence while preserving other admin values.
        if (configuredPostRoll == 3) {
            cfg.set("replay.post-roll-seconds", 0);
            plugin.saveConfig();
            configuredPostRoll = 0;
            plugin.getLogger().info("Migrated replay post-roll to 0 seconds for immediate clip saving.");
        }
        this.postRollMillis = configuredPostRoll * 1000L;
        this.maxFrames = Math.max(40, cfg.getInt("replay.max-frames-per-player", 260));
        this.maxClipsPerPlayer = Math.max(1, cfg.getInt("replay.max-clips-per-player", 20));
        this.maxStorageBytes = Math.max(16, cfg.getInt("replay.max-storage-mb", 256)) * 1024L * 1024L;
        this.retentionMillis = Math.max(1, cfg.getInt("replay.retention-days", 7)) * 86_400_000L;
        this.directory = plugin.getDataFolder().toPath().resolve("replays");
        this.writer = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(512), runnable -> {
                    Thread thread = new Thread(runnable, "PlayerCHEATSstats-ReplayWriter");
                    thread.setDaemon(true);
                    return thread;
                }, new ThreadPoolExecutor.AbortPolicy());

        if (!enabled) return;
        try {
            Files.createDirectories(directory);
        } catch (IOException error) {
            plugin.getLogger().warning("Replay storage could not be created: " + error.getMessage());
            return;
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::sampleOnlinePlayers,
                sampleIntervalTicks, sampleIntervalTicks);
        // Seed the rolling buffer immediately so detections during the first ticks
        // after startup can still produce a valid one-frame-or-longer replay.
        sampleOnlinePlayers();
        submitWriteTask(this::trimStorage);
        plugin.getLogger().info("Replay recorder enabled: rolling movement snapshots, immediate asynchronous clip saves.");
    }

    private void sampleOnlinePlayers() {
        if (!enabled) return;
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) recordFrame(player, now);
    }

    private void recordFrame(Player player, long timestamp) {
        Location location = player.getLocation();
        if (location.getWorld() == null) return;
        Vector velocity = player.getVelocity();
        Deque<Frame> frames = history.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayDeque<>());
        frames.addLast(new Frame(timestamp, location.getWorld().getUID(),
                location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(),
                velocity.getX(), velocity.getY(), velocity.getZ(), player.isOnGround()));
        while (frames.size() > maxFrames || (!frames.isEmpty()
                && timestamp - frames.peekFirst().time() > historyMillis + postRollMillis + 2_000L)) {
            frames.removeFirst();
        }
    }

    /** Records compact server events in a bounded per-player buffer for later clip analysis. */
    public void recordAiEvent(UUID player, AIAnalyzer.EventType type, long timestamp) {
        if (!enabled || player == null || type == null) return;
        Deque<AIAnalyzer.Event> events = aiEvents.computeIfAbsent(player, ignored -> new ArrayDeque<>());
        events.addLast(new AIAnalyzer.Event(timestamp, type));
        while (events.size() > AIAnalyzer.MAX_EVENTS) events.removeFirst();
        while (!events.isEmpty() && timestamp - events.peekFirst().timestampMillis()
                > AIAnalyzer.ANALYSIS_WINDOW_MS + postRollMillis) events.removeFirst();
    }

    /**
     * Starts a short capture around an accepted detection. Multiple detections for
     * the same player within the configured grouping window share one dormant clip.
     */
    public void capture(UUID uuid, String type, String context, long eventTime) {
        if (!enabled || uuid == null) return;
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> capture(uuid, type, context, eventTime));
            return;
        }
        long previous = lastCapture.getOrDefault(uuid, 0L);
        if (eventTime - previous < 2_500L) return;
        lastCapture.put(uuid, eventTime);

        // Add an exact event-time sample as a fallback; a detection must not be lost
        // because the periodic sampler has not reached its next tick yet.
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) recordFrame(player, eventTime);

        Pending capture = new Pending(uuid, eventTime, safe(type, 80), safe(context, 512));
        pending.computeIfAbsent(uuid, ignored -> new ArrayList<>()).add(capture);
        if (postRollMillis == 0) {
            finishCapture(uuid, capture);
        } else {
            long delayTicks = Math.max(1, (postRollMillis + 49) / 50);
            Bukkit.getScheduler().runTaskLater(plugin, () -> finishCapture(uuid, capture), delayTicks);
        }
    }

    private void finishCapture(UUID uuid, Pending capture) {
        List<Pending> captures = pending.get(uuid);
        if (captures == null || !captures.remove(capture)) return;
        if (captures.isEmpty()) pending.remove(uuid);

        Deque<Frame> source = history.get(uuid);
        if ((source == null || source.isEmpty()) && Bukkit.isPrimaryThread()) {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null && online.isOnline()) {
                recordFrame(online, capture.eventTime());
                source = history.get(uuid);
            }
        }
        if (source == null || source.isEmpty()) {
            plugin.getLogger().warning("Replay not saved for " + uuid + ": no movement frames were available.");
            return;
        }
        long from = capture.eventTime() - historyMillis;
        long to = capture.eventTime() + postRollMillis;
        List<Frame> snapshot = source.stream()
                .filter(frame -> frame.time() >= from && frame.time() <= to)
                .toList();
        if (snapshot.isEmpty()) {
            plugin.getLogger().warning("Replay not saved for " + uuid + ": event-time window contained no frames.");
            return;
        }

        String filename = uuid + "-" + capture.eventTime() + "-" + capture.type() + ".pcr";
        Path target = directory.resolve(filename);
        Deque<AIAnalyzer.Event> eventSource = aiEvents.get(uuid);
        List<AIAnalyzer.Event> eventSnapshot = eventSource == null ? List.of() : eventSource.stream()
                .filter(event -> event.timestampMillis() >= from && event.timestampMillis() <= to).toList();
        submitWriteTask(() -> writeClip(target, capture, snapshot, eventSnapshot));
    }

    private void writeClip(Path target, Pending capture, List<Frame> frames,
                           List<AIAnalyzer.Event> aiEvents) {
        try {
            Files.createDirectories(directory);
            try (var file = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                 var gzip = new GZIPOutputStream(new BufferedOutputStream(file));
                 var out = new DataOutputStream(gzip)) {
                out.writeInt(MAGIC);
                out.writeInt(FORMAT_VERSION);
                out.writeLong(capture.player().getMostSignificantBits());
                out.writeLong(capture.player().getLeastSignificantBits());
                out.writeLong(capture.eventTime());
                writeString(out, capture.type());
                writeString(out, capture.context());
                out.writeInt(frames.size());
                for (Frame frame : frames) {
                    out.writeLong(frame.time());
                    out.writeLong(frame.world().getMostSignificantBits());
                    out.writeLong(frame.world().getLeastSignificantBits());
                    out.writeDouble(frame.x());
                    out.writeDouble(frame.y());
                    out.writeDouble(frame.z());
                    out.writeFloat(frame.yaw());
                    out.writeFloat(frame.pitch());
                    out.writeDouble(frame.vx());
                    out.writeDouble(frame.vy());
                    out.writeDouble(frame.vz());
                    out.writeBoolean(frame.onGround());
                }
                out.writeInt(Math.min(aiEvents.size(), AIAnalyzer.MAX_EVENTS));
                for (int i = Math.max(0, aiEvents.size() - AIAnalyzer.MAX_EVENTS); i < aiEvents.size(); i++) {
                    AIAnalyzer.Event event = aiEvents.get(i);
                    out.writeLong(event.timestampMillis());
                    out.writeByte(event.type().ordinal());
                }
            }
            trimStorage();
            plugin.getLogger().info("Saved replay clip: " + target.getFileName()
                    + " (" + frames.size() + " frames).");
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
            // A duplicate event must never overwrite an existing replay.
        } catch (IOException error) {
            plugin.getLogger().log(java.util.logging.Level.WARNING,
                    "Could not save replay clip " + target.getFileName(), error);
        }
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = safe(value, 512).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 512) bytes = java.util.Arrays.copyOf(bytes, 512);
        out.writeShort(bytes.length);
        out.write(bytes);
    }

    private static String safe(String value, int maxLength) {
        if (value == null) return "";
        String clean = value.replace('\u0000', ' ');
        return clean.substring(0, Math.min(clean.length(), maxLength));
    }

    private void trimStorage() {
        if (!Files.isDirectory(directory)) return;
        try (var files = Files.list(directory)) {
            List<Path> clips = files.filter(path -> path.getFileName().toString().endsWith(".pcr"))
                    .sorted(Comparator.comparingLong(this::lastModified)).toList();
            long now = System.currentTimeMillis();
            Map<String, Integer> perPlayer = new HashMap<>();
            long totalBytes = 0;
            for (Path clip : clips) {
                try { totalBytes += Files.size(clip); } catch (IOException ignored) {}
            }
            for (Path clip : clips) {
                String name = clip.getFileName().toString();
                String player = name.length() >= 36 ? name.substring(0, 36) : name;
                int count = perPlayer.merge(player, 1, Integer::sum);
                long modified = lastModified(clip);
                boolean expired = modified > 0 && now - modified > retentionMillis;
                boolean tooMany = count > maxClipsPerPlayer;
                boolean overLimit = totalBytes > maxStorageBytes;
                if (expired || tooMany || overLimit) {
                    try {
                        long size = Files.size(clip);
                        if (Files.deleteIfExists(clip)) totalBytes -= size;
                        perPlayer.computeIfPresent(player, (ignored, current) -> Math.max(0, current - 1));
                    } catch (IOException error) {
                        plugin.getLogger().fine("Could not remove old replay " + name + ": " + error.getMessage());
                    }
                }
            }
        } catch (IOException error) {
            plugin.getLogger().warning("Replay cleanup failed: " + error.getMessage());
        }
    }

    private long lastModified(Path path) {
        try { return Files.getLastModifiedTime(path).toMillis(); }
        catch (IOException ignored) { return 0L; }
    }

    private void submitWriteTask(Runnable task) {
        try {
            writer.execute(task);
        } catch (java.util.concurrent.RejectedExecutionException rejected) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Replay writer queue is full; the replay task was rejected. Increase replay capacity or inspect disk I/O.",
                    rejected);
        }
    }

    /**
     * Finds and decodes the closest clip only when a viewer explicitly requests it.
     * Evidence and replay recording paths never call this method automatically.
     */
    public java.util.concurrent.CompletableFuture<java.util.Optional<ReplayClip>> loadNearestClip(
            UUID player, long evidenceTime) {
        if (!enabled || player == null) {
            return java.util.concurrent.CompletableFuture.completedFuture(java.util.Optional.empty());
        }
        var result = new java.util.concurrent.CompletableFuture<java.util.Optional<ReplayClip>>();
        try {
            writer.execute(() -> {
            try (var files = Files.list(directory)) {
                String prefix = player + "-";
                Path nearest = files.filter(path -> path.getFileName().toString().startsWith(prefix)
                                && path.getFileName().toString().endsWith(".pcr"))
                        .min(Comparator.comparingLong(path -> {
                            String name = path.getFileName().toString();
                            String rest = name.substring(prefix.length());
                            int separator = rest.indexOf('-');
                            if (separator <= 0) return Long.MAX_VALUE;
                            try {
                                return Math.abs(Long.parseLong(rest.substring(0, separator)) - evidenceTime);
                            } catch (NumberFormatException ignored) {
                                return Long.MAX_VALUE;
                            }
                        })).orElse(null);
                if (nearest == null) {
                    result.complete(java.util.Optional.empty());
                    return;
                }
                String name = nearest.getFileName().toString();
                String rest = name.substring(prefix.length());
                int separator = rest.indexOf('-');
                long clipTime = separator <= 0 ? Long.MIN_VALUE
                        : Long.parseLong(rest.substring(0, separator));
                if (Math.abs(clipTime - evidenceTime) > 5_000L) {
                    result.complete(java.util.Optional.empty());
                    return;
                }
                ReplayClip clip = new ReplayClipReader(directory).read(nearest);
                result.complete(java.util.Optional.of(clip));
            } catch (Exception error) {
                result.completeExceptionally(error);
            }
            });
        } catch (java.util.concurrent.RejectedExecutionException rejected) {
            result.completeExceptionally(rejected);
        }
        return result;
    }

    public void quit(UUID uuid) {
        if (!enabled) return;
        List<Pending> captures = new ArrayList<>(pending.getOrDefault(uuid, List.of()));
        for (Pending capture : captures) finishCapture(uuid, capture);
        history.remove(uuid);
        aiEvents.remove(uuid);
        lastCapture.remove(uuid);
    }

    public void shutdown() {
        if (!enabled) return;
        for (UUID uuid : new ArrayList<>(pending.keySet())) quit(uuid);
        writer.shutdown();
        try {
            if (!writer.awaitTermination(3, TimeUnit.SECONDS)) writer.shutdownNow();
        } catch (InterruptedException interrupted) {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
        history.clear();
        aiEvents.clear();
        pending.clear();
        lastCapture.clear();
    }
}
