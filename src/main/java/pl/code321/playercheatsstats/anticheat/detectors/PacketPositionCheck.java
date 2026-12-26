package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for packet position. */
public final class PacketPositionCheck {
    private PacketPositionCheck() {}
    public static boolean detect(double x,double y,double z){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Math.abs(x)<=3.0E7&&Math.abs(z)<=3.2E7&&y>=-2048&&y<=2048;}
}
