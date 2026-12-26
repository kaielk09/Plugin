package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for vertical motion. */
public final class VerticalMotionCheck {
    private VerticalMotionCheck() {}
    public static boolean detect(double accumulatedRise,double allowedRise){return Double.isFinite(accumulatedRise)&&Double.isFinite(allowedRise)&&allowedRise>=0&&accumulatedRise>allowedRise;}
}
