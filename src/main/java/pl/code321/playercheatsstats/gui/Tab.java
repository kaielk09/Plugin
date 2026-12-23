package pl.code321.playercheatsstats.gui;

import pl.code321.playercheatsstats.model.Category;

public enum Tab {
    OVERVIEW("NETHER_STAR", null),
    MOVEMENT("FEATHER", Category.MOVEMENT),
    COMBAT("SHIELD", Category.COMBAT),
    AIM("SPYGLASS", Category.AIM),
    INTERACTION("LEVER", Category.INTERACTION),
    MINING("RAW_IRON", Category.MINING),
    RISK("COMPASS", null),
    EVIDENCE("WRITABLE_BOOK", null),
    HISTORY("CLOCK", null),
    ALTS("NAME_TAG", null),
    REPORTS("PAPER", null),
    BEHAVIOR("REPEATER", Category.BEHAVIOR),
    DETAIL("BOOK", null);

    final String icon;
    final Category category;

    Tab(String icon, Category category) {
        this.icon = icon;
        this.category = category;
    }

    static Tab of(Category category) {
        return valueOf(category.name());
    }
}