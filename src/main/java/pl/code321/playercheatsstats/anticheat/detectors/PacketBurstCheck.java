package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for packet burst. */
public final class PacketBurstCheck {
    private PacketBurstCheck() {}
    public static boolean detect(int consecutiveWindows,int requiredWindows){return consecutiveWindows>=Math.max(2,requiredWindows);}
}
