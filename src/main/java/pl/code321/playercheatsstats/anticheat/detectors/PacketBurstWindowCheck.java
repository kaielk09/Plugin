package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: packet burst window. */
public final class PacketBurstWindowCheck {
    private PacketBurstWindowCheck() {}
    public static boolean overloaded(int packets,long elapsedMillis,int maximumPerSecond){if(elapsedMillis<=0||maximumPerSecond<=0||packets<0)return true;return packets*1000.0/elapsedMillis>maximumPerSecond;}
    public static int normalizedRate(int packets,long elapsedMillis){if(packets<0||elapsedMillis<=0)return Integer.MAX_VALUE;return (int)Math.min(Integer.MAX_VALUE,Math.round(packets*1000.0/elapsedMillis));}
}
