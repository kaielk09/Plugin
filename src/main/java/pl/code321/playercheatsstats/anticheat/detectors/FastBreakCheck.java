package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for fast break. */
public final class FastBreakCheck {
    private FastBreakCheck() {}
    public static boolean detect(long elapsedMillis,long expectedMillis,int pingMillis){long tolerance=Math.min(100,Math.max(0,pingMillis)/4L);return expectedMillis>=400&&elapsedMillis>=0&&elapsedMillis<expectedMillis/2+tolerance;}
}
