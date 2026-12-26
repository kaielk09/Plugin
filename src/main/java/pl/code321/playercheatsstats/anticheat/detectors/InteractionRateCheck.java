package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for interaction rate. */
public final class InteractionRateCheck {
    private InteractionRateCheck() {}
    public static boolean detect(int samples,double variation,long minIntervalMs,long maxIntervalMs){return samples>=30&&minIntervalMs>0&&maxIntervalMs>minIntervalMs&&Double.isFinite(variation)&&variation<0.03;}
}
