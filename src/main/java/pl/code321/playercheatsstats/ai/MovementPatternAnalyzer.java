package pl.code321.playercheatsstats.ai;

import pl.code321.playercheatsstats.replay.ReplayFrame;

import java.util.List;
import java.util.UUID;

/**
 * Bounded movement telemetry analysis. Position deltas are used instead of the
 * velocity vector because the latter is only the server-side impulse, not actual travel.
 */
final class MovementPatternAnalyzer {
    private static final int MAX_FRAMES = 512;
    private static final double HIGH_SPEED_BLOCKS_PER_SECOND = 12.0;
    private static final double MAX_CONTIGUOUS_DISTANCE = 8.0;

    AIAnalyzer.Finding analyze(List<ReplayFrame> source, List<AIAnalyzer.Event> events) {
        if (source == null || source.size() < 2) {
            return new AIAnalyzer.Finding("MOVEMENT_SPEED_OUTLIER",
                    AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Za mało próbek pozycji, aby porównać prędkość."));
        }

        int start = Math.max(0, source.size() - MAX_FRAMES);
        int valid = 0;
        int skipped = 0;
        int high = 0;
        int consecutive = 0;
        int longestRun = 0;
        double maxSpeed = 0.0;
        double totalSpeed = 0.0;
        ReplayFrame previous = null;

        for (int i = start; i < source.size(); i++) {
            ReplayFrame current = source.get(i);
            if (current == null || current.world() == null) {
                skipped++;
                previous = current;
                continue;
            }
            if (previous == null || previous.world() == null) {
                previous = current;
                continue;
            }

            long elapsed = current.time() - previous.time();
            if (elapsed < 25L || elapsed > 1_000L
                    || !previous.world().equals(current.world())
                    || movementExempt(events, previous.time(), current.time())) {
                skipped++;
                consecutive = 0;
                previous = current;
                continue;
            }

            double dx = current.x() - previous.x();
            double dz = current.z() - previous.z();
            double distance = Math.hypot(dx, dz);
            if (!Double.isFinite(distance) || distance > MAX_CONTIGUOUS_DISTANCE) {
                // Large jumps are treated as teleports/discontinuities, never as speed evidence.
                skipped++;
                consecutive = 0;
                previous = current;
                continue;
            }

            double speed = distance * 1_000.0 / elapsed;
            if (!Double.isFinite(speed)) {
                skipped++;
                previous = current;
                continue;
            }
            valid++;
            totalSpeed += speed;
            maxSpeed = Math.max(maxSpeed, speed);
            if (speed >= HIGH_SPEED_BLOCKS_PER_SECOND) {
                high++;
                consecutive++;
                longestRun = Math.max(longestRun, consecutive);
            } else {
                consecutive = 0;
            }
            previous = current;
        }

        if (valid == 0) {
            return new AIAnalyzer.Finding("MOVEMENT_SPEED_OUTLIER",
                    AIAnalyzer.PatternStatus.INSUFFICIENT_DATA, 0, 0,
                    List.of("Brak ciągłych, porównywalnych próbek ruchu.",
                            "Odrzucone próbki mogą wynikać z teleportu, zmiany świata lub zdarzenia wyłączającego ocenę ruchu."));
        }

        double average = totalSpeed / valid;
        List<String> reasons = new java.util.ArrayList<>();
        reasons.add(String.format(java.util.Locale.ROOT,
                "Przeanalizowano %d odstępów; średnia prędkość pozioma %.2f bloku/s, maksimum %.2f bloku/s.",
                valid, average, maxSpeed));
        reasons.add("Odrzucone nieciągłe/wyłączone odstępy: " + skipped + ".");
        if (longestRun >= 3) {
            reasons.add(high + " odstępów przekroczyło próg obserwacyjny "
                    + HIGH_SPEED_BLOCKS_PER_SECOND + " bloku/s; najdłuższa seria: " + longestRun + ".");
            reasons.add("To słaby sygnał do ręcznej kontroli: efekty, pojazdy, elytra, pluginy ruchu i nietypowe warunki mogą zmieniać prędkość.");
            return new AIAnalyzer.Finding("MOVEMENT_SPEED_OUTLIER",
                    AIAnalyzer.PatternStatus.WEAK_SIGNAL, 20, longestRun, reasons);
        }

        reasons.add("Nie wykryto utrzymanej serii przekroczeń progu obserwacyjnego.");
        return new AIAnalyzer.Finding("MOVEMENT_SPEED_OUTLIER",
                AIAnalyzer.PatternStatus.NO_PATTERN, 0, high, reasons);
    }

    private boolean movementExempt(List<AIAnalyzer.Event> events, long from, long to) {
        if (events == null || events.isEmpty()) return false;
        long lower = from - 500L;
        long upper = to + 500L;
        for (AIAnalyzer.Event event : events) {
            if (event == null || event.timestampMillis() < lower || event.timestampMillis() > upper) continue;
            switch (event.type()) {
                case PLAYER_TELEPORT, GAME_MODE_CHANGE, FLIGHT_TOGGLE,
                     GLIDE_TOGGLE, RIPTIDE, VEHICLE_EXIT, PLAYER_VELOCITY,
                     PLAYER_RESPAWN, DAMAGE_RECEIVED -> {
                    return true;
                }
                default -> { }
            }
        }
        return false;
    }
}
