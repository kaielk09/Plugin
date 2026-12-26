package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for aim lock. */
public final class AimLockCheck {
    private AimLockCheck() {}
    public static boolean detect(double angularErrorDegrees,int consecutiveHits){return Double.isFinite(angularErrorDegrees)&&angularErrorDegrees<1.5&&consecutiveHits>=15;}
}
