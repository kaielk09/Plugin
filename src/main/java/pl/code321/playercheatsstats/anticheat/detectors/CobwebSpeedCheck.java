package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for cobweb speed. */
public final class CobwebSpeedCheck {
    private CobwebSpeedCheck() {}
    public static boolean detect(double measuredSpeed,double allowedSpeed){return Double.isFinite(measuredSpeed)&&Double.isFinite(allowedSpeed)&&allowedSpeed>0&&measuredSpeed>allowedSpeed;}
}
