package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for attack interval. */
public final class AttackIntervalCheck {
    private AttackIntervalCheck() {}
    public static boolean detect(int samples,double coefficientOfVariation,int minimumSamples,double maxVariation){return samples>=minimumSamples&&Double.isFinite(coefficientOfVariation)&&coefficientOfVariation>=0&&coefficientOfVariation<maxVariation;}
}
