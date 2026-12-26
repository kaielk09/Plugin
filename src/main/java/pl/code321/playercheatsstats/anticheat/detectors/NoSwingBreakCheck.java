package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for no swing break. */
public final class NoSwingBreakCheck {
    private NoSwingBreakCheck() {}
    public static boolean detect(long millisSinceLastSwing,boolean hasRecentDigStart){return hasRecentDigStart&&millisSinceLastSwing>250;}
}
