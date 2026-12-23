package pl.code321.playercheatsstats.model;

public enum Level {
    NORMAL("&2", "GREEN_STAINED_GLASS_PANE"),
    LOW("&a", "LIME_STAINED_GLASS_PANE"),
    MEDIUM("&e", "YELLOW_STAINED_GLASS_PANE"),
    HIGH("&6", "ORANGE_STAINED_GLASS_PANE"),
    CRITICAL("&c", "RED_STAINED_GLASS_PANE");

    private final String color;
    private final String pane;

    Level(String color, String pane) {
        this.color = color;
        this.pane = pane;
    }

    public String color() {
        return color;
    }

    public String pane() {
        return pane;
    }

    public static Level of(int score, int[] bounds) {
        int index = 0;
        while (index < bounds.length && index < 4 && score >= bounds[index]) index++;
        return values()[index];
    }
}