package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for invalid break. */
public final class InvalidBreakCheck {
    private InvalidBreakCheck() {}
    public static boolean detect(boolean hasActiveDig,boolean sameBlock,boolean survival){return survival&&hasActiveDig&&!sameBlock;}
}
