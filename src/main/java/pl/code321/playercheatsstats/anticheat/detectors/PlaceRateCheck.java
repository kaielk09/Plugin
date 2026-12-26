package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for place rate. */
public final class PlaceRateCheck {
    private PlaceRateCheck() {}
    public static boolean detect(int placements,int windowSeconds,int allowedPerSecond){return windowSeconds>0&&placements>allowedPerSecond*windowSeconds;}
}
