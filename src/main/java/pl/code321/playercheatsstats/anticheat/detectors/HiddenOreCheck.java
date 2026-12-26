package pl.code321.playercheatsstats.anticheat.detectors;

/** Independent server-side validation rule for hidden ore. */
public final class HiddenOreCheck {
    private HiddenOreCheck() {}
    public static boolean detect(int sampledStone,int hiddenOres,double minimumRatio){return sampledStone>=300&&hiddenOres>=0&&hiddenOres/(double)sampledStone>minimumRatio;}
}
