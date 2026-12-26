package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: interaction state. */
public final class InteractionStateCheck {
    private InteractionStateCheck() {}
    public static boolean invalidTargetState(boolean targetExists,boolean targetLoaded,boolean interactionAllowed){return !targetExists||!targetLoaded||!interactionAllowed;}
    public static boolean impossibleReach(double distance,double maximumReach){return !Double.isFinite(distance)||!Double.isFinite(maximumReach)||maximumReach<=0||distance>maximumReach;}
}
