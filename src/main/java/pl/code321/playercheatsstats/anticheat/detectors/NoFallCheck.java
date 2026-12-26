package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for no fall. */
public final class NoFallCheck {
    private NoFallCheck() {}
    public static boolean detect(double fallDistance,boolean serverObservedDamage,boolean exempt){return !exempt&&!serverObservedDamage&&Double.isFinite(fallDistance)&&fallDistance>=6.0;}
}
