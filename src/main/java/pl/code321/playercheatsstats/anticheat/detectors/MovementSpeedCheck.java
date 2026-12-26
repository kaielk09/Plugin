package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for movement speed. */
public final class MovementSpeedCheck {
    private MovementSpeedCheck() {}
    public static boolean detect(double measuredSpeed,double allowedSpeed){return Double.isFinite(measuredSpeed)&&Double.isFinite(allowedSpeed)&&allowedSpeed>0&&measuredSpeed>allowedSpeed;}
}
