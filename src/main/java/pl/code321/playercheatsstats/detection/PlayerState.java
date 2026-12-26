package pl.code321.playercheatsstats.detection;

import org.bukkit.Location;
import pl.code321.playercheatsstats.model.Category;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Short-lived measurements of one online player. Touched only on the main thread. */
public class PlayerState {
    final UUID uuid;
    final CompletableFuture<Long> session;
    long lastFlush;
    final Map<Category, Long> observed = new EnumMap<>(Category.class);

    long graceUntil;
    long windowStart;
    double windowDistance;
    int fastWindows;
    int hoverTicks;
    double airRise;
    long cobwebWindowStart;
    double cobwebDistance;
    int cobwebFastWindows;

    final Deque<Long> swings = new ArrayDeque<>();
    final Deque<Long> attackIntervals = new ArrayDeque<>();
    final Deque<Long> reachHits = new ArrayDeque<>();
    UUID reachTarget;
    final Deque<Long> occludedHits = new ArrayDeque<>();
    UUID occludedTarget;
    final Deque<Long> recentHits = new ArrayDeque<>();
    final Set<UUID> recentTargets = new HashSet<>();
    long lastAttack;
    long blockAttacksUntil;

    final Deque<Float> yawSteps = new ArrayDeque<>();
    final Deque<Float> pitchSteps = new ArrayDeque<>();
    final Deque<Long> snaps = new ArrayDeque<>();
    long lastSnap;
    int lockedHits;

    final Deque<Long> places = new ArrayDeque<>();
    final Deque<Long> clicks = new ArrayDeque<>();
    final Deque<Long> interactIntervals = new ArrayDeque<>();
    long lastInteract;
    final Deque<Long> crystalUses = new ArrayDeque<>();
    final Deque<Long> anchorUses = new ArrayDeque<>();
    final Deque<Long> totemPops = new ArrayDeque<>();
    final Deque<Long> fastTotemReplacements = new ArrayDeque<>();
    long lastTotemPopAt;

    Location digBlock;
    long digStart;
    int digTicks;
    boolean digInstant;
    String digMaterial;
    int minedStone;
    int hiddenOres;

    int minuteAttacks;
    int minuteBreaks;
    int minutePlaces;
    double minuteDistance;
    boolean minuteDirty;
    final Set<String> minuteViews = new HashSet<>();
    int repetitiveMinutes;

    PlayerState(UUID uuid, CompletableFuture<Long> session, long now) {
        this.uuid = uuid;
        this.session = session;
        this.lastFlush = now;
        this.windowStart = now;
        this.cobwebWindowStart = now;
    }

    void observe(Category category) {
        observed.merge(category, 1L, Long::sum);
    }

    void grace(long millis) {
        graceUntil = Math.max(graceUntil, System.currentTimeMillis() + millis);
        fastWindows = 0;
        hoverTicks = 0;
        airRise = 0;
        windowDistance = 0;
        windowStart = System.currentTimeMillis();
        cobwebDistance = 0;
        cobwebFastWindows = 0;
        cobwebWindowStart = windowStart;
    }

    static void trim(Deque<Long> times, long now, long window) {
        while (!times.isEmpty() && now - times.peekFirst() > window) times.pollFirst();
    }

    static <T> void push(Deque<T> deque, T value, int limit) {
        deque.addLast(value);
        while (deque.size() > limit) deque.pollFirst();
    }
}