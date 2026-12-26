package pl.code321.playercheatsstats.anticheat.detectors;

/** Server-side packet/state validation primitive: action order. */
public final class ActionOrderCheck {
    private ActionOrderCheck() {}
    public static boolean attackBeforeSpawn(long attackTick,long targetSpawnTick){return attackTick<targetSpawnTick;}
    public static boolean actionOutsideSession(long actionTick,long joinTick,long quitTick){return actionTick<joinTick||(quitTick>=0&&actionTick>quitTick);}
}
