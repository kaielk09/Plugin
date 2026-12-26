package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: rotation delta. */
public final class RotationDeltaCheck {
    private RotationDeltaCheck() {}
    public static boolean exceeds(float previousYaw,float yaw,float previousPitch,float pitch,float maxYaw,float maxPitch){if(!Float.isFinite(previousYaw)||!Float.isFinite(yaw)||!Float.isFinite(previousPitch)||!Float.isFinite(pitch))return true;return Math.abs(wrap(yaw-previousYaw))>maxYaw||Math.abs(pitch-previousPitch)>maxPitch;}
    public static float wrap(float angle){float value=angle%360f;if(value>=180f)value-=360f;if(value< -180f)value+=360f;return value;}
}
