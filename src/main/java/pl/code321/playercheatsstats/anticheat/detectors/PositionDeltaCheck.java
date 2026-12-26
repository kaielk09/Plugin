package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: position delta. */
public final class PositionDeltaCheck {
    private PositionDeltaCheck() {}
    public static boolean exceeds(double dx,double dy,double dz,double maxHorizontal,double maxVertical){if(!Double.isFinite(dx)||!Double.isFinite(dy)||!Double.isFinite(dz)||maxHorizontal<=0||maxVertical<=0)return true;return Math.hypot(dx,dz)>maxHorizontal||Math.abs(dy)>maxVertical;}
    public static double horizontal(double dx,double dz){return Double.isFinite(dx)&&Double.isFinite(dz)?Math.hypot(dx,dz):Double.POSITIVE_INFINITY;}
}
