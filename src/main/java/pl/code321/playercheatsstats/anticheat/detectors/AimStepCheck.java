package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for aim step. */
public final class AimStepCheck {
    private AimStepCheck() {}
    public static boolean detect(int identicalSteps,int sampleSize,int minimumIdentical){return sampleSize>=20&&identicalSteps>=minimumIdentical;}
}
