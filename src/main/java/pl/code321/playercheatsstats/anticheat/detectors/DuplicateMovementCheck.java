package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for duplicate movement. */
public final class DuplicateMovementCheck {
    private DuplicateMovementCheck() {}
    public static boolean detect(int identicalPositionPackets,int minimum){return identicalPositionPackets>=Math.max(5,minimum);}
}
