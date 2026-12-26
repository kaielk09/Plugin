package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for flight. */
public final class FlightCheck {
    private FlightCheck() {}
    public static boolean detect(int unsupportedTicks,double verticalDrift,boolean exempt){return !exempt&&unsupportedTicks>=40&&Double.isFinite(verticalDrift)&&Math.abs(verticalDrift)<0.08;}
}
