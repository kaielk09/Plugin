package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for packet rate. */
public final class PacketRateCheck {
    private PacketRateCheck() {}
    public static boolean detect(int packetsPerSecond,int configuredLimit){return packetsPerSecond>Math.max(1,configuredLimit);}
}
