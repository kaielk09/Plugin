package pl.code321.playercheatsstats.model;

import static pl.code321.playercheatsstats.model.Category.*;

public enum AnomalyType {
    SPEED_SUSTAINED(MOVEMENT, 0.60, 0.75),
    COBWEB_SPEED(MOVEMENT, 0.90, 0.90),
    HOVER(MOVEMENT, 0.75, 0.80),
    IMPOSSIBLE_ASCENT(MOVEMENT, 0.70, 0.75),
    PACKET_RATE_BURST(MOVEMENT, 0.30, 0.35),
    INVALID_MOVEMENT_PACKET(MOVEMENT, 0.95, 0.95),
    INVALID_ROTATION_PACKET(MOVEMENT, 0.95, 0.95),
    HIGH_ATTACK_RATE(COMBAT, 0.45, 0.70),
    REACH(COMBAT, 0.65, 0.65),
    REGULAR_ATTACKS(COMBAT, 0.40, 0.55),
    MULTI_TARGET(COMBAT, 0.55, 0.70),
    HIT_OUTSIDE_VIEW(COMBAT, 0.65, 0.65),
    OCCLUDED_HIT(COMBAT, 0.80, 0.65),
    CRYSTAL_USE_BURST(COMBAT, 0.40, 0.40),
    ANCHOR_USE_BURST(COMBAT, 0.40, 0.40),
    TOTEM_BURST(COMBAT, 0.30, 0.30),
    TOTEM_REPLACE_FAST(COMBAT, 0.55, 0.65),
    AIM_SNAP(AIM, 0.50, 0.55),
    AIM_CONSTANT_STEP(AIM, 0.45, 0.60),
    AIM_CONSTANT_PITCH_STEP(AIM, 0.45, 0.60),
    AIM_LOCK(AIM, 0.45, 0.50),
    PLACE_RATE(INTERACTION, 0.45, 0.65),
    REGULAR_INTERACTION(INTERACTION, 0.35, 0.60),
    FAST_INVENTORY(INTERACTION, 0.30, 0.50),
    FAR_INTERACTION(INTERACTION, 0.55, 0.65),
    SCAFFOLD_PATTERN(INTERACTION, 0.45, 0.45),
    FAST_BREAK(MINING, 0.65, 0.70),
    HIDDEN_ORE_RATIO(MINING, 0.35, 0.40),
    BASELINE_DEVIATION(BEHAVIOR, 0.30, 0.50),
    REPETITIVE_ACTIONS(BEHAVIOR, 0.25, 0.45),
    GRIM_MOVEMENT(MOVEMENT, 0.78, 0.82),
    GRIM_COMBAT(COMBAT, 0.78, 0.82),
    GRIM_AIM(AIM, 0.72, 0.78),
    GRIM_INTERACTION(INTERACTION, 0.72, 0.78),
    GRIM_MINING(MINING, 0.75, 0.80),
    GRIM_MISC(BEHAVIOR, 0.68, 0.72);

    private final Category category;
    private final double severity;
    private final double quality;

    AnomalyType(Category category, double severity, double quality) {
        this.category = category;
        this.severity = severity;
        this.quality = quality;
    }

    public Category category() { return category; }
    public double severity() { return severity; }
    public double quality() { return quality; }
}