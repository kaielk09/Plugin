package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for inventory rate. */
public final class InventoryRateCheck {
    private InventoryRateCheck() {}
    public static boolean detect(int clicks,int windowSeconds,int allowedPerSecond){return windowSeconds>0&&clicks>allowedPerSecond*windowSeconds;}
}
