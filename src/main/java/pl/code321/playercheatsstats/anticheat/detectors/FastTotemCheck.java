package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for fast totem. */
public final class FastTotemCheck {
    private FastTotemCheck() {}
    public static boolean detect(long millisAfterTotemPop,int maximumMillis){return millisAfterTotemPop>=0&&millisAfterTotemPop<=maximumMillis;}
}
