package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for attack rate. */
public final class AttackRateCheck {
    private AttackRateCheck() {}
    public static boolean detect(int attacks,int windowSeconds,int maxCps){return windowSeconds>0&&attacks>maxCps*windowSeconds;}
}
