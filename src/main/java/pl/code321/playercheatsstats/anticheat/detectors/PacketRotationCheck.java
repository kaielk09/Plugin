package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for packet rotation. */
public final class PacketRotationCheck {
    private PacketRotationCheck() {}
    public static boolean detect(float yaw,float pitch){return Float.isFinite(yaw)&&Float.isFinite(pitch)&&Math.abs(pitch)<=90.0001f&&Math.abs(yaw)<=1.0E7f;}
}
