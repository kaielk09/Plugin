package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: packet sequence. */
public final class PacketSequenceCheck {
    private PacketSequenceCheck() {}
    public static boolean outOfOrder(long sequence,long previous){return sequence<=previous;}
    public static boolean gapTooLarge(long sequence,long previous,long maxGap){return sequence>previous&&maxGap>0&&sequence-previous>maxGap;}
}
