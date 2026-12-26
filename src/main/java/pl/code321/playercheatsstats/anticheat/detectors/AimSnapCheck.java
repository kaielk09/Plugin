package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for aim snap. */
public final class AimSnapCheck {
    private AimSnapCheck() {}
    public static boolean detect(double rotationDegrees,long millisBeforeAttack){return Double.isFinite(rotationDegrees)&&Math.abs(rotationDegrees)>60&&millisBeforeAttack>=0&&millisBeforeAttack<=75;}
}
