package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for scaffold pattern. */
public final class ScaffoldPatternCheck {
    private ScaffoldPatternCheck() {}
    public static boolean detect(int consecutiveElevatedPlacements,double horizontalTravel,int minimumPlacements){return consecutiveElevatedPlacements>=minimumPlacements&&Double.isFinite(horizontalTravel)&&horizontalTravel<0.35;}
}
