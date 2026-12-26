package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for far interaction. */
public final class FarInteractionCheck {
    private FarInteractionCheck() {}
    public static boolean detect(double distance,double allowedRange){return Double.isFinite(distance)&&Double.isFinite(allowedRange)&&allowedRange>0&&distance>allowedRange;}
}
