package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: ground transition. */
public final class GroundTransitionCheck {
    private GroundTransitionCheck() {}
    public static boolean suspicious(boolean claimedGround,boolean serverGround,int repeatedMismatch,int threshold){return claimedGround!=serverGround&&repeatedMismatch>=Math.max(3,threshold);}
    public static int nextMismatchCount(boolean claimedGround,boolean serverGround,int current){return claimedGround==serverGround?0:Math.min(1000,current+1);}
}
