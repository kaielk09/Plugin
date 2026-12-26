package pl.code321.playercheatsstats.anticheat.detectors;

import pl.code321.playercheatsstats.model.AnomalyType;
import pl.code321.playercheatsstats.model.Category;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Central index of server-observable detection signals.
 *
 * A catalog entry is backed by an AnomalyType emitted by an analyzer; it is not
 * an alias or a fabricated independent cheat detector. Client-only visuals such
 * as ESP/FullBright cannot be proven by a Paper server.
 */
public final class DetectorRegistry {
    private static final List<DetectorDefinition> DEFINITIONS = build();

    private static final List<Class<?>> IMPLEMENTATIONS = List.of(
        PacketPositionCheck.class,
        PacketRotationCheck.class,
        PacketRateCheck.class,
        PacketBurstCheck.class,
        DuplicateMovementCheck.class,
        GroundSpoofCheck.class,
        NoFallCheck.class,
        FlightCheck.class,
        MovementSpeedCheck.class,
        VerticalMotionCheck.class,
        CobwebSpeedCheck.class,
        ReachCheck.class,
        AttackRateCheck.class,
        AttackIntervalCheck.class,
        MultiTargetCheck.class,
        OccludedHitCheck.class,
        AimSnapCheck.class,
        AimStepCheck.class,
        AimLockCheck.class,
        FarInteractionCheck.class,
        InteractionRateCheck.class,
        PlaceRateCheck.class,
        InventoryRateCheck.class,
        FastBreakCheck.class,
        InvalidBreakCheck.class,
        HiddenOreCheck.class,
        NoSwingBreakCheck.class,
        ScaffoldPatternCheck.class,
        FastTotemCheck.class,
        PacketOrderCheck.class,
        PacketStateCheck.class,
        PositionDeltaCheck.class,
        RotationDeltaCheck.class,
        GroundTransitionCheck.class,
        PacketSequenceCheck.class,
        PacketBurstWindowCheck.class,
        ActionOrderCheck.class,
        MovementConsistencyCheck.class,
        InteractionStateCheck.class
    );

    public static List<Class<?>> implementations() { return IMPLEMENTATIONS; }
    public static int implementationCount() { return IMPLEMENTATIONS.size(); }

    private DetectorRegistry() {}

    public static List<DetectorDefinition> all() {
        return DEFINITIONS;
    }

    public static List<DetectorDefinition> forCategory(Category category) {
        Objects.requireNonNull(category, "category");
        return DEFINITIONS.stream().filter(definition -> definition.category() == category).toList();
    }

    public static DetectorDefinition find(String id) {
        if (id == null || id.isBlank()) return null;
        String normalized = id.trim().toUpperCase(Locale.ROOT);
        return DEFINITIONS.stream().filter(definition -> definition.id().equals(normalized))
                .findFirst().orElse(null);
    }

    private static List<DetectorDefinition> build() {
        List<DetectorDefinition> definitions = new ArrayList<>();
        for (AnomalyType type : AnomalyType.values()) {
            definitions.add(new DetectorDefinition(
                    type.name(),
                    type.category(),
                    type.severity(),
                    type.quality(),
                    evidenceDescription(type)
            ));
        }
        return Collections.unmodifiableList(definitions);
    }

    private static String evidenceDescription(AnomalyType type) {
        return switch (type) {
            case SPEED_SUSTAINED -> "Powtarzalny pomiar prędkości ruchu ponad limitem po uwzględnieniu mechanik.";
            case COBWEB_SPEED -> "Prędkość w pajęczynie przekraczająca konserwatywny limit.";
            case HOVER -> "Długotrwały brak podparcia przy niemal stałej wysokości.";
            case IMPOSSIBLE_ASCENT -> "Wznoszenie bez podparcia ponad limit uwzględniający Jump Boost.";
            case HIGH_ATTACK_RATE -> "Nadmierna liczba zarejestrowanych prób ataku w oknie czasowym.";
            case REACH -> "Trafienia poza zasięgiem obliczonym z atrybutów, przedmiotu, pingu i ruchu celu.";
            case REGULAR_ATTACKS -> "Nienaturalnie mała zmienność odstępów między atakami.";
            case MULTI_TARGET -> "Trafienia w wiele celów w bardzo krótkim oknie.";
            case OCCLUDED_HIT -> "Powtarzające się trafienia bez linii widzenia.";
            case FAST_BREAK -> "Czas niszczenia bloku krótszy od ostrożnego oszacowania serwera.";
            case HIDDEN_ORE_RATIO -> "Nietypowy udział ukrytych rud w dużej próbce wydobycia.";
            default -> "Sygnał serwerowy typu " + type.name() + "; interpretuj razem z innymi dowodami.";
        };
    }

    public record DetectorDefinition(
            String id,
            Category category,
            double severity,
            double quality,
            String evidenceDescription
    ) {
        public DetectorDefinition {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            Objects.requireNonNull(evidenceDescription, "evidenceDescription");
            if (severity < 0 || severity > 1 || quality < 0 || quality > 1) {
                throw new IllegalArgumentException("severity and quality must be between 0 and 1");
            }
        }
    }
}
