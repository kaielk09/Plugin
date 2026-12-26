package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for packet order. */
public final class PacketOrderCheck {
    private PacketOrderCheck() {}
    public static boolean detect(long sequence,long previousSequence){return sequence<=previousSequence;}
}
