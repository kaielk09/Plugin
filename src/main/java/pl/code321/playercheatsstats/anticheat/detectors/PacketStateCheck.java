package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: packet state. */
public final class PacketStateCheck {
    private PacketStateCheck() {}
    public static boolean valid(boolean hasPosition,boolean hasRotation,boolean onGround){return hasPosition||hasRotation||onGround||(!hasPosition&&!hasRotation);}
    public static boolean invalidFiniteState(double x,double y,double z,float yaw,float pitch){return !Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(yaw)||!Float.isFinite(pitch);}
}
