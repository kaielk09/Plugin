package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for reach. */
public final class ReachCheck {
    private ReachCheck() {}
    public static boolean detect(double measuredDistance,double allowedDistance){return Double.isFinite(measuredDistance)&&Double.isFinite(allowedDistance)&&allowedDistance>0&&measuredDistance>allowedDistance;}
}
