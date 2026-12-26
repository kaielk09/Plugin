package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for occluded hit. */
public final class OccludedHitCheck {
    private OccludedHitCheck() {}
    public static boolean detect(int repeatedOccludedHits,int minimumHits){return repeatedOccludedHits>=Math.max(2,minimumHits);}
}
