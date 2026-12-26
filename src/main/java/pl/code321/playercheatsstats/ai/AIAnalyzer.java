package pl.code321.playercheatsstats.ai;

import pl.code321.playercheatsstats.replay.ReplayClip;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Small, deterministic PCS AI rule engine.
 *
 * This first version analyzes structured server observations; it does not load a
 * neural model, contact an external API, or execute downloaded cheat code.
 * Results describe signal strength, never proof that a player is cheating.
 */
public final class AIAnalyzer {
    public static final int MAX_EVENTS = 512;
    public static final long ANALYSIS_WINDOW_MS = 60_000L;
    public static final long TOTEM_REPLACEMENT_WINDOW_MS = 1_500L;

    public enum EventType {
        TOTEM_POP,
        OFFHAND_TOTEM_REPLACED,
        MANUAL_OFFHAND_SWAP,
        DAMAGE_RECEIVED,
        INVENTORY_ACTION,
        HOTBAR_SLOT_CHANGE,
        ENTITY_ATTACK,
        PLAYER_SWING,
        BLOCK_INTERACTION,
        BLOCK_PLACE,
        BLOCK_BREAK,
        CRYSTAL_USE,
        ANCHOR_USE,
        PLAYER_TELEPORT,
        GAME_MODE_CHANGE,
        FLIGHT_TOGGLE,
        GLIDE_TOGGLE,
        RIPTIDE,
        VEHICLE_EXIT,
        SPRINT_TOGGLE,
        SNEAK_TOGGLE,
        PLAYER_VELOCITY,
        PLAYER_RESPAWN
    }

    public enum PatternStatus {
        INSUFFICIENT_DATA,
        NO_PATTERN,
        WEAK_SIGNAL,
        REPEATED_SIGNAL
    }

    /** Timestamped, compact observation. Keep details out of this hot-path object. */
    public record Event(long timestampMillis, EventType type) {
        public Event {
            Objects.requireNonNull(type, "type");
        }
    }

    public record Finding(
            String patternId,
            PatternStatus status,
            int signalStrength,
            int matchedSequences,
            List<String> reasons
    ) {
        public Finding {
            Objects.requireNonNull(patternId, "patternId");
            Objects.requireNonNull(status, "status");
            signalStrength = Math.max(0, Math.min(100, signalStrength));
            reasons = List.copyOf(reasons);
        }
    }

    public record Analysis(int eventsAnalyzed, List<Finding> findings, boolean truncated) {
        public Analysis {
            findings = List.copyOf(findings);
        }
    }

    /**
     * Analyzes at most 512 observations from the last 60 seconds.
     * The input may be unsorted; only this small bounded copy is sorted.
     */
    public Analysis analyze(List<Event> source, long nowMillis) {
        if (source == null || source.isEmpty()) {
            return new Analysis(0, List.of(new Finding(
                    "AUTOTOTEM", PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Brak obserwacji do analizy."))), false);
        }

        int start = Math.max(0, source.size() - MAX_EVENTS);
        boolean truncated = start > 0;
        List<Event> events = new ArrayList<>(Math.min(source.size(), MAX_EVENTS));
        for (int i = start; i < source.size(); i++) {
            Event event = source.get(i);
            if (event != null && nowMillis - event.timestampMillis() >= 0
                    && nowMillis - event.timestampMillis() <= ANALYSIS_WINDOW_MS) {
                events.add(event);
            }
        }
        events.sort(Comparator.comparingLong(Event::timestampMillis));

        if (events.isEmpty()) {
            return new Analysis(0, List.of(new Finding(
                    "AUTOTOTEM", PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Brak aktualnych obserwacji z ostatnich 60 sekund."))), truncated);
        }

        return new Analysis(events.size(), List.of(analyzeAutoTotem(events)), truncated);
    }

    /** Analyze the exact selected clip. Movement is descriptive telemetry, not a verdict. */
    public Analysis analyzeReplay(ReplayClip clip) {
        Objects.requireNonNull(clip, "clip");
        List<Finding> findings = new ArrayList<>();
        int eventCount = 0;
        boolean truncated = false;
        if (!clip.aiEvents().isEmpty()) {
            Analysis eventAnalysis = analyze(clip.aiEvents(), clip.eventTime() + 30_000L);
            findings.addAll(eventAnalysis.findings());
            findings.add(analyzeActionContext(clip.aiEvents()));
            findings.add(analyzeClickRhythm(clip.aiEvents()));
            findings.add(analyzeInventoryRhythm(clip.aiEvents()));
            // Additional server-observable automation signals. These remain weak evidence:
            // efficient legitimate mining/building can produce the same short bursts.
            findings.add(analyzeBurst(clip.aiEvents(), EventType.BLOCK_BREAK, "FAST_MINING", 12));
            findings.add(analyzeBurst(clip.aiEvents(), EventType.BLOCK_PLACE, "FAST_PLACE", 12));
            findings.add(analyzeBurst(clip.aiEvents(), EventType.BLOCK_INTERACTION, "FAST_INTERACTION", 16));
            findings.add(analyzeBurst(clip.aiEvents(), EventType.CRYSTAL_USE, "AUTOCRYSTAL", 8));
            findings.add(analyzeBurst(clip.aiEvents(), EventType.ANCHOR_USE, "AUTOANCHOR", 8));
            findings.add(new CombatPatternAnalyzer().analyze(clip.aiEvents()));
            eventCount = eventAnalysis.eventsAnalyzed();
            truncated = eventAnalysis.truncated();
        } else {
            findings.add(new Finding("EVENT_COVERAGE", PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Klip nie zawiera zarejestrowanych zdarzeń ekwipunku i walki.",
                            "Nie można na jego podstawie ocenić AutoTotem ani innych wzorców zdarzeń.")));
        }
        findings.add(new MovementPatternAnalyzer().analyze(clip.frames(), clip.aiEvents()));
        if (!clip.frames().isEmpty()) {
            double maxHorizontal = 0.0, sumHorizontal = 0.0, maxVertical = 0.0;
            int valid = 0, worldChanges = 0;
            java.util.UUID previousWorld = null;
            for (var frame : clip.frames()) {
                double horizontal = Math.hypot(frame.velocityX(), frame.velocityZ());
                if (!Double.isFinite(horizontal) || !Double.isFinite(frame.velocityY())) continue;
                maxHorizontal = Math.max(maxHorizontal, horizontal);
                maxVertical = Math.max(maxVertical, Math.abs(frame.velocityY()));
                sumHorizontal += horizontal;
                valid++;
                if (previousWorld != null && !previousWorld.equals(frame.world())) worldChanges++;
                previousWorld = frame.world();
            }
            long duration = Math.max(0L, clip.frames().getLast().time() - clip.frames().getFirst().time());
            double average = valid == 0 ? 0.0 : sumHorizontal / valid;
            findings.add(new Finding("MOVEMENT_TELEMETRY", PatternStatus.NO_PATTERN, 0, valid,
                    List.of("Próbki ruchu: " + valid + "/" + clip.frames().size() + "; czas klipu: " + duration + " ms.",
                            String.format(java.util.Locale.ROOT,
                                    "Prędkość pozioma: średnia %.3f, maksymalna %.3f; maksymalna |Y| %.3f.",
                                    average, maxHorizontal, maxVertical),
                            "Zmiany świata w klipie: " + worldChanges + ".",
                            "To opis zarejestrowanego ruchu, nie samodzielny werdykt o cheacie.")));
        } else {
            findings.add(new Finding("MOVEMENT_TELEMETRY", PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Klip nie zawiera próbek ruchu.")));
        }
        findings.add(SignalFusion.summarize(findings));
        return new Analysis(eventCount, findings, truncated);
    }

    private List<Event> ordered(List<Event> events) {
        List<Event> copy = new ArrayList<>(events);
        copy.sort(Comparator.comparingLong(Event::timestampMillis));
        if (copy.size() > MAX_EVENTS) return new ArrayList<>(copy.subList(copy.size() - MAX_EVENTS, copy.size()));
        return copy;
    }

    private Finding analyzeClickRhythm(List<Event> source) {
        List<Long> times = ordered(source).stream()
                .filter(event -> event.type() == EventType.PLAYER_SWING)
                .map(Event::timestampMillis).toList();
        return rhythmFinding("AUTOCLICKER_TIMING", times, 20, 0.035,
                "Rytm ataków może być bardzo regularny; to słaby sygnał, bo gracze też mogą klikać rytmicznie.");
    }

    private Finding analyzeInventoryRhythm(List<Event> source) {
        List<Long> times = ordered(source).stream()
                .filter(event -> event.type() == EventType.INVENTORY_ACTION)
                .map(Event::timestampMillis).toList();
        return rhythmFinding("INVENTORY_MACRO_TIMING", times, 20, 0.025,
                "Powtarzalny rytm kliknięć ekwipunku może wskazywać makro, ale może też wynikać z ręcznego działania.");
    }

    private Finding rhythmFinding(String id, List<Long> times, int minimumIntervals,
                                  double maxVariation, String warning) {
        if (times.size() <= minimumIntervals) {
            return new Finding(id, PatternStatus.INSUFFICIENT_DATA, 0, times.size(),
                    List.of("Za mało zdarzeń do oceny regularności (potrzeba co najmniej "
                            + (minimumIntervals + 1) + ")."));
        }

        // Primitive bounded arrays avoid boxing every interval and keep allocation predictable.
        long[] intervals = new long[Math.min(MAX_EVENTS, times.size() - 1)];
        int count = 0;
        double mean = 0.0;
        for (int i = 1; i < times.size() && count < intervals.length; i++) {
            long interval = times.get(i) - times.get(i - 1);
            if (interval >= 25L && interval <= 1_000L) {
                intervals[count++] = interval;
                mean += interval;
            }
        }
        if (count <= minimumIntervals) {
            return new Finding(id, PatternStatus.INSUFFICIENT_DATA, 0, count,
                    List.of("Za mało prawidłowych odstępów czasowych do oceny rytmu."));
        }

        mean /= count;
        double variance = 0.0;
        for (int i = 0; i < count; i++) {
            double delta = intervals[i] - mean;
            variance += delta * delta;
        }
        double coefficient = mean <= 0.0 ? 1.0 : Math.sqrt(variance / count) / mean;

        long[] sorted = java.util.Arrays.copyOf(intervals, count);
        java.util.Arrays.sort(sorted);
        double median = median(sorted);
        long[] deviations = new long[count];
        for (int i = 0; i < count; i++) deviations[i] = Math.round(Math.abs(intervals[i] - median));
        java.util.Arrays.sort(deviations);
        double medianAbsoluteDeviation = median(deviations);
        double robustVariation = median <= 0.0 ? 1.0 : medianAbsoluteDeviation / median;

        // Both classic dispersion and robust median deviation must be unusually low.
        // This reduces false positives from a short regular streak or isolated timing spikes.
        if (coefficient > maxVariation || robustVariation > maxVariation) {
            return new Finding(id, PatternStatus.NO_PATTERN, 0, count,
                    List.of(String.format(java.util.Locale.ROOT,
                            "Brak stabilnego rytmu (średnia %.1f ms, CV %.3f, mediana %.1f ms, MAD %.1f ms).",
                            mean, coefficient, median, medianAbsoluteDeviation)));
        }
        return new Finding(id, PatternStatus.WEAK_SIGNAL, 20, count,
                List.of(String.format(java.util.Locale.ROOT,
                                "Wykryto stabilny rytm w %d odstępach (średnia %.1f ms, CV %.3f, mediana %.1f ms, MAD %.1f ms).",
                                count, mean, coefficient, median, medianAbsoluteDeviation),
                        warning,
                        "Analiza czasu zdarzeń nie widzi fizycznych kliknięć ani intencji gracza; wynik wymaga korelacji z innymi danymi."));
    }

    private double median(long[] sortedValues) {
        int middle = sortedValues.length / 2;
        if ((sortedValues.length & 1) == 1) return sortedValues[middle];
        return (sortedValues[middle - 1] + sortedValues[middle]) / 2.0;
    }

    private Finding analyzeBurst(List<Event> source, EventType type, String id, int threshold) {
        List<Event> events = ordered(source);
        List<Long> window = new ArrayList<>();
        int bursts = 0;
        int maximum = 0;
        for (Event event : events) {
            if (event.type() != type) continue;
            window.add(event.timestampMillis());
            while (!window.isEmpty() && event.timestampMillis() - window.getFirst() > 2_000L) {
                window.removeFirst();
            }
            maximum = Math.max(maximum, window.size());
            if (window.size() >= threshold) {
                bursts++;
                window.clear();
            }
        }
        if (maximum < threshold) {
            return new Finding(id, PatternStatus.NO_PATTERN, 0, maximum,
                    List.of("Nie osiągnięto progu " + threshold + " zdarzeń w oknie 2 sekund."));
        }
        return new Finding(id, bursts >= 2 ? PatternStatus.REPEATED_SIGNAL : PatternStatus.WEAK_SIGNAL,
                bursts >= 2 ? 40 : 25, bursts,
                List.of("Wykryto serię użyć: maksymalnie " + maximum + " zdarzeń w 2 s.",
                        "Szybkie użycia mogą wynikać z normalnej walki; wynik nie potwierdza cheata."));
    }

    private Finding analyzeActionContext(List<Event> events) {
        int damage = 0, attacks = 0, swings = 0, inventory = 0, hotbar = 0;
        int interactions = 0, places = 0, breaks = 0, crystals = 0, anchors = 0;
        int teleports = 0, gameModes = 0, flight = 0, glides = 0, sprint = 0, sneak = 0, vehicles = 0;
        for (Event event : events) {
            switch (event.type()) {
                case DAMAGE_RECEIVED -> damage++;
                case ENTITY_ATTACK -> attacks++;
                case PLAYER_SWING -> swings++;
                case INVENTORY_ACTION -> inventory++;
                case HOTBAR_SLOT_CHANGE -> hotbar++;
                case BLOCK_INTERACTION -> interactions++;
                case BLOCK_PLACE -> places++;
                case BLOCK_BREAK -> breaks++;
                case CRYSTAL_USE -> crystals++;
                case ANCHOR_USE -> anchors++;
                case PLAYER_TELEPORT -> teleports++;
                case GAME_MODE_CHANGE -> gameModes++;
                case FLIGHT_TOGGLE -> flight++;
                case GLIDE_TOGGLE, RIPTIDE -> glides++;
                case SPRINT_TOGGLE -> sprint++;
                case SNEAK_TOGGLE -> sneak++;
                case VEHICLE_EXIT -> vehicles++;
                default -> { }
            }
        }
        return new Finding("ACTION_CONTEXT", PatternStatus.NO_PATTERN, 0, events.size(),
                List.of("W kontekście klipu: otrzymane obrażenia " + damage + ", ataki " + attacks
                                + ", machnięcia " + swings + ".",
                        "Ekwipunek " + inventory + ", zmiany hotbara " + hotbar
                                + ", interakcje " + interactions + ", postawione bloki " + places
                                + ", zniszczone bloki " + breaks + ".",
                        "Użycia kryształów " + crystals + ", kotwic " + anchors + ".",
                        "Kontekst ruchu: teleporty " + teleports + ", zmiany trybu " + gameModes
                                + ", lot " + flight + ", elytra/riptide " + glides
                                + ", wyjścia z pojazdu " + vehicles + ".",
                        "Sprint " + sprint + ", kucanie " + sneak + ".",
                        "Są to zarejestrowane zdarzenia serwera; brak zdarzenia nie oznacza braku działania klienta."));
    }

    private Finding analyzeAutoTotem(List<Event> events) {
        int matched = 0;
        int manual = 0;
        int pops = 0;
        boolean[] replacementConsumed = new boolean[events.size()];

        for (int i = 0; i < events.size(); i++) {
            Event pop = events.get(i);
            if (pop.type() != EventType.TOTEM_POP) continue;
            pops++;

            int replacementIndex = -1;
            for (int j = i + 1; j < events.size(); j++) {
                Event next = events.get(j);
                long elapsed = next.timestampMillis() - pop.timestampMillis();
                if (elapsed > TOTEM_REPLACEMENT_WINDOW_MS) break;
                if (elapsed < 0) continue;
                if (next.type() == EventType.OFFHAND_TOTEM_REPLACED && !replacementConsumed[j]) {
                    replacementIndex = j;
                    replacementConsumed[j] = true;
                    break;
                }
            }
            if (replacementIndex < 0) continue;

            long replacementTime = events.get(replacementIndex).timestampMillis();
            boolean manualSwap = false;
            for (int j = i + 1; j <= replacementIndex; j++) {
                Event between = events.get(j);
                if (between.type() == EventType.MANUAL_OFFHAND_SWAP
                        && Math.abs(between.timestampMillis() - replacementTime) <= 300L) {
                    manualSwap = true;
                    break;
                }
            }
            if (manualSwap) manual++;
            else matched++;
        }

        if (pops == 0) {
            return new Finding("AUTOTOTEM", PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Nie zarejestrowano aktywacji totemu."));
        }
        if (matched == 0) {
            List<String> reasons = new ArrayList<>();
            reasons.add("Nie znaleziono szybkiej, nieoznaczonej jako ręczna wymiany po aktywacji totemu.");
            if (manual > 0) reasons.add("Wykryto ręczne zdarzenie zamiany; nie traktuj go jako automatyzacji.");
            return new Finding("AUTOTOTEM", PatternStatus.NO_PATTERN, 0, 0, reasons);
        }

        if (matched == 1) {
            return new Finding("AUTOTOTEM", PatternStatus.WEAK_SIGNAL, 20, matched,
                    List.of("Jedna szybka wymiana po aktywacji totemu.",
                            "Pojedynczy przypadek może być normalną reakcją gracza."));
        }

        int strength = matched >= 4 ? 60 : matched >= 3 ? 45 : 30;
        List<String> reasons = new ArrayList<>();
        reasons.add(matched + " szybkich wymian po aktywacji totemu bez oznaczonego ręcznego zdarzenia.");
        reasons.add("Wzorzec powtarzalny, ale nadal nie stanowi dowodu używania AutoTotem.");
        if (manual > 0) reasons.add(manual + " sekwencji zawierało ręczne zdarzenie zamiany i zostało pominiętych.");
        return new Finding("AUTOTOTEM", PatternStatus.REPEATED_SIGNAL, strength, matched, reasons);
    }
}
