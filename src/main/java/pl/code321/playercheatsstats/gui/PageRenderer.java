package pl.code321.playercheatsstats.gui;

import com.cryptomorin.xseries.XMaterial;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.*;
import pl.code321.playercheatsstats.util.Format;

import java.util.*;
import java.util.function.Consumer;

class PageRenderer {
    private static final int[] LIST_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    // Main navigation stays intentionally small; detection categories open from the overview cards.
    private static final Tab[] NAVIGATION = {Tab.OVERVIEW, Tab.EVIDENCE, Tab.HISTORY, Tab.RISK, Tab.ALTS, Tab.REPORTS};
    private static final int[] NAVIGATION_SLOTS = {46, 47, 48, 50, 51, 52};

    private final GuiManager gui;
    private final ConfigurationManager config;

    PageRenderer(GuiManager gui, ConfigurationManager config) {
        this.gui = gui;
        this.config = config;
    }

    private String t(String key, Object... args) {
        return config.text("gui." + key, args);
    }

    private String accent() {
        return config.main().getString("gui.accent-color", "&6");
    }

    private Level level(int score) {
        return Level.of(score, config.levels());
    }

    String title(Menu menu) {
        return t("title", menu.data.profile().name(), t("tab." + menu.view.tab()));
    }

    void render(Menu menu) {
        if (menu.inventory == null) {
            menu.inventory = Bukkit.createInventory(menu, 54, ConfigurationManager.color(title(menu)));
        }
        menu.inventory.clear();
        menu.actions.clear();
        frame(menu);
        switch (menu.view.tab()) {
            case OVERVIEW -> overview(menu);
            case RISK -> risk(menu);
            case EVIDENCE -> evidenceList(menu);
            case DETAIL -> detail(menu);
            case HISTORY -> history(menu);
            case ALTS -> alts(menu);
            case REPORTS -> reports(menu);
            default -> category(menu, menu.view.tab().category);
        }
    }

    private void frame(Menu menu) {
        String background = config.main().getString("gui.background-material", "BLACK_STAINED_GLASS_PANE");
        ItemStack filler = item(background, " ", List.of());
        for (int slot = 0; slot < 9; slot++) menu.inventory.setItem(slot, filler);
        for (int slot = 45; slot < 54; slot++) menu.inventory.setItem(slot, filler);
        menu.inventory.setItem(4, head(menu));
        set(menu, 0, "IRON_INGOT", "&6&lPCS", List.of("&8PlayerCHEATSstats", "&7Monitoring dashboard"));
        set(menu, 2, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("dashboard"), List.of("&8" + t("tab." + menu.view.tab())));
        set(menu, 6, "ENDER_EYE", "&6&l" + t("live-analysis"), List.of("&8" + t("not-proof")));
        set(menu, 8, "LIGHTNING_ROD", "&6&l" + t("signals"), List.of("&8" + t("evidence-count", menu.data.evidence().size())));
        var profile = menu.data.profile();
        boolean online = Bukkit.getPlayer(profile.uuid()) != null;
        set(menu, 1, online ? "LIME_DYE" : "GRAY_DYE",
                (online ? "&a● " : "&8● ") + t(online ? "online" : "offline"),
                List.of("&8" + profile.name()));
        set(menu, 3, "CLOCK", accent() + t("playtime", Format.duration(profile.playtime())), 
                List.of(t("sessions", profile.sessions())));
        set(menu, 5, "CALENDAR", accent() + t("last-join", Format.date(profile.lastJoin())), 
                List.of(t("first-join", Format.date(profile.firstJoin()))));
        set(menu, 7, "PAPER", "&6" + t("observations", menu.data.score().observations()),
                List.of(t("evidence-count", menu.data.evidence().size())));

        for (int i = 0; i < NAVIGATION.length; i++) navigation(menu, NAVIGATION_SLOTS[i], NAVIGATION[i]);
        button(menu, 45, "ARROW", t("back"), List.of(), click -> {
            Menu.View previous = menu.back.poll();
            gui.show(menu, previous != null ? previous : Menu.View.of(Tab.OVERVIEW), false);
        });
        button(menu, 49, "SUNFLOWER", t("refresh"), List.of(), click -> {
            if (menu.inventory.getViewers().stream().findFirst().orElse(null)
                    instanceof org.bukkit.entity.Player viewer) gui.refresh(viewer, menu);
        });
        button(menu, 53, "BARRIER", t("close"), List.of(), click -> gui.close(menu));
    }

    private void navigation(Menu menu, int slot, Tab tab) {
        boolean active = menu.view.tab() == tab;
        String prefix = active ? accent() + "&l◆ " : "&7";
        button(menu, slot, tab.icon, prefix + t("tab." + tab),
                List.of(active ? t("current-tab") : t("open-tab")),
                click -> gui.show(menu, Menu.View.of(tab), true));
    }

    private ItemStack head(Menu menu) {
        var profile = menu.data.profile();
        boolean online = Bukkit.getPlayer(profile.uuid()) != null;
        int suspicion = menu.data.score().score();
        ItemStack head = item("PLAYER_HEAD", accent() + "&l" + profile.name(), List.of(
                "&8" + profile.uuid(),
                t("status", t(online ? "online" : "offline")),
                t("playtime", Format.duration(profile.playtime())),
                Format.bar(suspicion, Format.suspicionColor(suspicion))));
        if (head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(profile.uuid()));
            head.setItemMeta(meta);
        }
        return head;
    }

    private List<String> scoreLore(int score, int confidence, long observations) {
        Level level = level(score);
        List<String> lore = new ArrayList<>();
        lore.add(Format.bar(observations > 0 || score > 0 ? score : -1, Format.suspicionColor(score)));
        lore.add(level.color() + config.text("level." + level));
        lore.add(t("confidence", confidence));
        if (confidence < 40) lore.add(t("low-confidence"));
        lore.add(t("observations", observations));
        return lore;
    }

    private void mainScore(Menu menu, int slot) {
        CheatSuspicionScore score = menu.data.score();
        Level level = level(score.score());
        List<String> lore = scoreLore(score.score(), score.confidence(), score.observations());
        lore.add(t("updated", Format.date(score.calculatedAt())));
        lore.add(t("not-proof"));
        String color = Format.suspicionColor(score.score());
        if (!lore.isEmpty()) lore.set(0, Format.bar(score.score(), color));
        String label = score.score() >= 50 ? t("suspected-status") : t("no-strong-signal");
        lore.add(label);
        lore.add(t("cheat-suspicion-note"));
        set(menu, slot, level.pane(), color + "&l" + t("css") + " " + score.score() + "%", lore);
    }

    private void categoryCard(Menu menu, int slot, Category category) {
        CategoryScore score = menu.data.score().categories().get(category);
        List<String> lore = scoreLore(score.score(), score.confidence(), score.observations());
        lore.add(Format.bar(score.score(), Format.suspicionColor(score.score())));
        lore.add(t("evidence-count", score.evidenceCount()));
        lore.add(t("open"));
        Tab tab = Tab.of(category);
        button(menu, slot, tab.icon, level(score.score()).color() + config.text("category." + category), lore,
                click -> gui.show(menu, Menu.View.of(tab), true));
    }

    private void overview(Menu menu) {
        var data = menu.data;
        var score = data.score();

        // Three key numbers first, then six compact category shortcuts.
        set(menu, 11, "EXPERIENCE_BOTTLE", accent() + t("confidence", score.confidence()),
                List.of(Format.bar(score.confidence(), accent()), t("observations", score.observations())));
        mainScore(menu, 13);
        set(menu, 15, "ENDER_EYE", accent() + t("observations", score.observations()),
                List.of(t("evidence-count", data.evidence().size())));

        int[] slots = {20, 21, 22, 23, 24, 25};
        for (int i = 0; i < slots.length; i++) categoryCard(menu, slots[i], Category.values()[i]);

        set(menu, 29, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("latest"),
                List.of(t("latest-hint")));
        if (data.evidence().isEmpty()) {
            set(menu, 31, "GRAY_DYE", accent() + t("latest"), List.of(t("none")));
        } else {
            evidenceItem(menu, 31, data.evidence().getFirst());
        }
        set(menu, 33, "PAPER", accent() + "&l" + t("quick-note"),
                List.of(t("not-proof"), t("quick-note-hint")));
    }

    /** Oldest on the left, newest on the right. */
    private void chart(Menu menu, int firstSlot, int categoryIndex) {
        var history = menu.data.history();
        int count = Math.min(9, history.size());
        if (count == 0) {
            set(menu, firstSlot + 4, "GRAY_DYE", accent() + t("score-history"), List.of(t("none")));
            return;
        }
        for (int i = 0; i < count; i++) {
            var snapshot = history.get(count - 1 - i);
            int value = categoryIndex < 0 ? snapshot.score() : snapshot.categories()[categoryIndex];
            Level level = level(value);
            set(menu, firstSlot + i, level.pane(), level.color() + value + "%",
                    List.of(t("time", Format.date(snapshot.time())), Format.bar(value, level.color())));
        }
    }

    private void category(Menu menu, Category category) {
        CategoryScore score = menu.data.score().categories().get(category);
        set(menu, 10, "BOOK", "&6&l" + config.text("category." + category),
                List.of(t("category-detail-hint")));
        set(menu, 12, level(score.score()).pane(), level(score.score()).color() + "&l" + t("css") + " " + score.score() + "%",
                scoreLore(score.score(), score.confidence(), score.observations()));
        set(menu, 14, "EXPERIENCE_BOTTLE", "&6" + t("analysis-confidence"),
                List.of(Format.bar(score.confidence(), accent()), t("observations", score.observations())));
        set(menu, 16, "WRITABLE_BOOK", "&6" + t("evidence-count", score.evidenceCount()),
                List.of(t("all-evidence"), t("open")));
        menu.actions.put(16, click -> gui.show(menu,
                new Menu.View(Tab.EVIDENCE, 0, category, false, 0, 0), true));

        var own = menu.data.evidence().stream().filter(e -> e.category() == category).limit(7).toList();
        set(menu, 18, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("latest"),
                List.of(t("recent-category-hint")));
        if (own.isEmpty()) set(menu, 22, "GRAY_DYE", accent() + t("latest"), List.of(t("none")));
        for (int i = 0; i < own.size(); i++) evidenceItem(menu, 19 + i, own.get(i));
        set(menu, 26, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("score-history"),
                List.of(t("score-history-hint")));
        chart(menu, 27, category.ordinal());
    }

    private void risk(Menu menu) {
        set(menu, 9, "COMPASS", "&6&l" + t("risk-overview"),
                List.of(t("risk-subtitle")));
        mainScore(menu, 13);
        int[] slots = {10, 11, 12, 14, 15, 16};
        for (int i = 0; i < slots.length; i++) categoryCard(menu, slots[i], Category.values()[i]);
        set(menu, 18, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("highest-signals"),
                List.of(t("highest-signals-hint")));
        var top = menu.data.evidence().stream()
                .sorted(Comparator.comparingDouble((Evidence e) -> e.severity() * e.quality()).reversed()
                        .thenComparing(Comparator.comparingLong(Evidence::time).reversed()))
                .limit(3).toList();
        for (int i = 0; i < top.size(); i++) evidenceItem(menu, 19 + i, top.get(i));
        set(menu, 22, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("recent-signals"),
                List.of(t("recent-signals-hint")));
        var recent = menu.data.evidence().stream().limit(3).toList();
        for (int i = 0; i < recent.size(); i++) evidenceItem(menu, 23 + i, recent.get(i));
        chart(menu, 27, -1);
    }

    private void evidenceItem(Menu menu, int slot, Evidence e) {
        Level level = level(Format.percent(e.severity()));
        int severity = Format.percent(e.severity());
        int quality = Format.percent(e.quality());
        int confidence = pl.code321.playercheatsstats.detection.DetectionConfidence.calculate(e, menu.data.evidence());
        button(menu, slot, level.pane(), level.color() + "&l" + config.text("anomaly." + e.type()), List.of(
                        t("detection-confidence", confidence, t("confidence-band." + pl.code321.playercheatsstats.detection.DetectionConfidence.band(confidence))),
                        Format.bar(confidence, confidence >= 90 ? "&a" : confidence >= 50 ? "&e" : "&c"),
                        t("category", config.text("category." + e.category())),
                        t("severity", severity),
                        Format.bar(quality, accent()),
                        t("time", Format.date(e.time())),
                        t("not-proof"),
                        t("open")),
                click -> gui.show(menu, new Menu.View(Tab.DETAIL, 0, null, false, 0, e.id()), true));
    }

    private <T> void paginate(Menu menu, List<T> entries, java.util.function.BiConsumer<Integer, T> draw) {
        int pages = Math.max(1, (entries.size() + LIST_SLOTS.length - 1) / LIST_SLOTS.length);
        int page = Math.min(menu.view.page(), pages - 1);
        if (entries.isEmpty()) set(menu, 13, "GRAY_DYE", t("none"), List.of());
        for (int i = 0; i < LIST_SLOTS.length && page * LIST_SLOTS.length + i < entries.size(); i++) {
            draw.accept(LIST_SLOTS[i], entries.get(page * LIST_SLOTS.length + i));
        }
        List<String> lore = List.of(t("page", page + 1, pages));
        if (page > 0) button(menu, 27, "ARROW", t("previous"), lore,
                click -> gui.show(menu, menu.view.page(page - 1), false));
        if (page < pages - 1) button(menu, 35, "ARROW", t("next"), lore,
                click -> gui.show(menu, menu.view.page(page + 1), false));
        set(menu, 31, "PAPER", t("page", page + 1, pages), List.of());
    }

    private void evidenceList(Menu menu) {
        set(menu, 9, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("evidence"),
                List.of(t("evidence-subtitle", menu.data.evidence().size())));
        var view = menu.view;
        var entries = new ArrayList<>(menu.data.evidence().stream()
                .filter(e -> view.filter() == null || e.category() == view.filter()).toList());
        if (view.oldestFirst()) Collections.reverse(entries);
        paginate(menu, entries, (slot, e) -> evidenceItem(menu, slot, e));
        String filterName = view.filter() == null ? t("all") : config.text("category." + view.filter());
        button(menu, 29, "HOPPER", accent() + t("filter", filterName), List.of(t("switch-view")), click -> {
            int next = view.filter() == null ? 0 : view.filter().ordinal() + 1;
            Category filter = next < Category.values().length ? Category.values()[next] : null;
            gui.show(menu, new Menu.View(Tab.EVIDENCE, 0, filter, view.oldestFirst(), 0, 0), false);
        });
        button(menu, 33, "COMPARATOR", accent() + t(view.oldestFirst() ? "sort-old" : "sort-new"),
                List.of(t("switch-view")), click ->
                        gui.show(menu, new Menu.View(Tab.EVIDENCE, 0, view.filter(), !view.oldestFirst(), 0, 0), false));
    }

    private void detail(Menu menu) {
        Evidence e = menu.data.evidence().stream().filter(x -> x.id() == menu.view.evidenceId()).findFirst()
                .orElse(null);
        if (e == null) {
            set(menu, 13, "GRAY_DYE", t("none"), List.of());
            return;
        }
        set(menu, 10, "GRAY_STAINED_GLASS_PANE", "&6&l" + t("evidence-detail"),
                List.of(t("detail-subtitle")));
        set(menu, 13, "WRITTEN_BOOK", level(Format.percent(e.severity())).color() + "&l"
                + config.text("anomaly." + e.type()), List.of(t("id", e.id()), t("time", Format.date(e.time())),
                t("category", config.text("category." + e.category())), t("not-proof"), "&8" + e.uuid()));
        set(menu, 20, "REDSTONE", level(Format.percent(e.severity())).color() + "&l" + t("severity", Format.percent(e.severity())),
                List.of(Format.bar(Format.percent(e.severity()), level(Format.percent(e.severity())).color())));
        set(menu, 21, "SPYGLASS", accent() + "&l" + t("quality", Format.percent(e.quality())),
                List.of(Format.bar(Format.percent(e.quality()), accent()), t("measurement-note")));
        int confidence = pl.code321.playercheatsstats.detection.DetectionConfidence.calculate(e, menu.data.evidence());
        String confidenceColor = confidence >= 90 ? "&a" : confidence >= 75 ? "&2" : confidence >= 50 ? "&e" : confidence >= 25 ? "&6" : "&c";
        set(menu, 25, "EXPERIENCE_BOTTLE", confidenceColor + "&l"
                        + t("detection-confidence", confidence, t("confidence-band." + pl.code321.playercheatsstats.detection.DetectionConfidence.band(confidence))),
                List.of(Format.bar(confidence, confidenceColor), t("confidence-is-signal")));
        List<String> context = new ArrayList<>();
        String rawContext = e.context() == null || e.context().isBlank() ? t("no-context") : e.context();
        for (String part : rawContext.split(";\\s*")) context.add("&f• " + part);
        set(menu, 22, "OAK_SIGN", accent() + "&l" + t("context", ""), context);
        int current = new pl.code321.playercheatsstats.score.SuspicionScoreManager(config.scoreSettings())
                .impact(menu.data.evidence(), e, menu.data.score().calculatedAt());
        set(menu, 23, "GOLD_NUGGET", accent() + "&l" + t("current-impact", current),
                List.of(t("impact", (int) e.impact()), t("impact-note")));
        set(menu, 24, "COMPASS", accent() + "&l" + t("category", config.text("category." + e.category())),
                List.of(t("open-category")));
        menu.actions.put(24, click -> gui.show(menu, Menu.View.of(Tab.of(e.category())), true));

        // Replay Viewer remains a placeholder; PCS AI now analyzes the exact linked clip.
        button(menu, 30, "SPYGLASS", accent() + "&l" + t("replay-open"),
                List.of(t("replay-description"), t("replay-pending")),
                click -> notifyViewer(menu, "replay-pending"));
        button(menu, 32, "PAPER", "&6&l" + t("ai-open"),
                List.of(t("ai-description"), "&7Analiza lokalna Java; bez GPU i zewnętrznego API."),
                click -> gui.analyze(menu, e));
        if (menu.aiResultMaterial != null && menu.aiResultTitle != null) {
            set(menu, 41, menu.aiResultMaterial, menu.aiResultTitle, menu.aiResultLore);
        }
    }

    private void notifyViewer(Menu menu, String key) {
        menu.inventory.getViewers().stream()
                .filter(org.bukkit.entity.Player.class::isInstance)
                .map(org.bukkit.entity.Player.class::cast)
                .filter(org.bukkit.entity.Player::isOnline)
                .findFirst()
                .ifPresent(viewer -> viewer.sendMessage(ConfigurationManager.color(t(key))));
    }

    private void history(Menu menu) {
        int mode = menu.view.mode();
        set(menu, 9, "CLOCK", "&6&l" + t("history"),
                List.of(t("history-subtitle")));
        if (mode == 0) {
            paginate(menu, menu.data.sessions(), (slot, s) -> set(menu, slot, "CLOCK", accent() + t("session"),
                    List.of(t("time", Format.date(s.start())), t("duration", Format.duration(s.end() - s.start())))));
        } else if (mode == 1) {
            paginate(menu, menu.data.history(), (slot, s) -> set(menu, slot, level(s.score()).pane(),
                    level(s.score()).color() + s.score() + "%",
                    List.of(t("time", Format.date(s.time())), t("confidence", s.confidence()))));
        } else {
            paginate(menu, menu.data.evidence(), (slot, e) -> evidenceItem(menu, slot, e));
        }
        String[] keys = {"history-sessions", "history-scores", "history-anomalies"};
        button(menu, 29, "HOPPER", accent() + t(keys[mode]), List.of(t("switch-view")), click ->
                gui.show(menu, new Menu.View(Tab.HISTORY, 0, null, false, (mode + 1) % 3, 0), false));
    }

    private void alts(Menu menu) {
        set(menu, 9, "NAME_TAG", "&6&l" + t("alts"),
                List.of(t("alts-subtitle", menu.data.alts().size()), t("alt-note")));
        if (!config.privacy().getBoolean("alt-analysis", true)) {
            set(menu, 13, "BARRIER", t("alt-disabled"), List.of());
            return;
        }
        if (menu.data.alts().isEmpty()) {
            set(menu, 13, "GRAY_DYE", t("none"), List.of(t("alts-empty")));
            return;
        }
        paginate(menu, menu.data.alts(), (slot, alt) -> button(menu, slot, "NAME_TAG", accent() + alt.name(), List.of(
                "&8" + alt.uuid(),
                t("first-join", Format.date(alt.firstSeen())),
                t("last-join", Format.date(alt.lastSeen())),
                t("alt-basis", alt.sharedHashes()),
                t("alt-shared", alt.accountsOnNetwork()),
                t("alt-overlap", Format.duration(alt.overlap())),
                t("alt-confidence", alt.confidence()),
                t("alt-note"),
                t("open")), click -> {
            if (menu.inventory.getViewers().stream().findFirst().orElse(null)
                    instanceof org.bukkit.entity.Player viewer) gui.open(viewer, alt.uuid());
        }));
    }

    private void reports(Menu menu) {
        set(menu, 9, "PAPER", "&6&l" + t("reports"),
                List.of(t("reports-subtitle", menu.data.reports().size())));
        button(menu, 8, "WRITABLE_BOOK", "&6&l" + t("generate"),
                List.of(t("report-folder"), t("report-generate-hint")), click -> gui.report(menu));
        var names = menu.data.reports();
        if (names.isEmpty()) {
            set(menu, 22, "GRAY_DYE", t("reports-empty"), List.of(t("report-empty-hint")));
            return;
        }
        paginate(menu, names, (slot, name) -> button(menu, slot, "PAPER", "&f" + t("report-file"),
                List.of("&7" + name, t("report-stored"), "&eClick to show server path"), click -> {
                    var viewer = menu.inventory.getViewers().stream().filter(
                            org.bukkit.entity.Player.class::isInstance)
                            .map(org.bukkit.entity.Player.class::cast).findFirst().orElse(null);
                    if (viewer != null && viewer.isOnline() && viewer.hasPermission(GuiManager.PERMISSION)) {
                        viewer.sendMessage(ConfigurationManager.color(config.text("gui.report-open-path",
                                "plugins/PlayerCHEATSstats/reports/" + name)));
                    }
                }));
    }

    private void set(Menu menu, int slot, String material, String name, List<String> lore) {
        menu.inventory.setItem(slot, item(material, name, lore));
    }

    private void button(Menu menu, int slot, String material, String name, List<String> lore,
                        Consumer<ClickType> action) {
        set(menu, slot, material, name, lore);
        menu.actions.put(slot, action);
    }

    private static ItemStack item(String material, String name, List<String> lore) {
        ItemStack item = XMaterial.matchXMaterial(material).map(XMaterial::parseItem)
                .orElseGet(() -> XMaterial.matchXMaterial("STONE").map(XMaterial::parseItem).orElseThrow());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ConfigurationManager.color(name).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore.stream()
                .map(line -> ConfigurationManager.color(line).decoration(TextDecoration.ITALIC, false))
                .toList());
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }
}