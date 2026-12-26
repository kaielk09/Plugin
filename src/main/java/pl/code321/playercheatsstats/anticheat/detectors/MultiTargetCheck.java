package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for multi target. */
public final class MultiTargetCheck {
    private MultiTargetCheck() {}
    public static boolean detect(int uniquePlayerTargets,int minimumTargets){return uniquePlayerTargets>=Math.max(2,minimumTargets);}
}
