package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for ground spoof. */
public final class GroundSpoofCheck {
    private GroundSpoofCheck() {}
    public static boolean detect(int consecutiveGroundMismatches,int minimum){return consecutiveGroundMismatches>=Math.max(3,minimum);}
}
