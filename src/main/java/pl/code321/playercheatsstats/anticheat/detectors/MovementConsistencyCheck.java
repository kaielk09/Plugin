package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: movement consistency. */
public final class MovementConsistencyCheck {
    private MovementConsistencyCheck() {}
    public static boolean impossibleGroundRise(boolean onGround,double verticalDelta,double tolerance){return onGround&&Double.isFinite(verticalDelta)&&verticalDelta>Math.max(0,tolerance);}
    public static boolean stationaryClaimMismatch(double dx,double dy,double dz,boolean positionChanged){if(!Double.isFinite(dx)||!Double.isFinite(dy)||!Double.isFinite(dz))return true;return !positionChanged&&(Math.abs(dx)+Math.abs(dy)+Math.abs(dz)>1.0E-6);}
}
