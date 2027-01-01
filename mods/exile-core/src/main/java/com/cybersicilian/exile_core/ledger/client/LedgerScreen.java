package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.bestiary.Specimen;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.compat.jei.JeiHold;
import com.cybersicilian.exile_core.bestiary.client.SpecimenPage;
import com.cybersicilian.exile_core.ledger.ChartPage;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import com.cybersicilian.exile_core.ledger.LastPage;
import com.cybersicilian.exile_core.ledger.RealmPage;
import com.cybersicilian.exile_core.ledger.ResearchPage;
import com.cybersicilian.exile_core.ledger.TonguesPage;
import com.cybersicilian.exile_core.ledger.WantedPage;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger (#51; Design tab: the Ledger holds every progression surface), an open journal filling the screen (Ian,
 * 2026-12-02: "better organized, and to look more... journally"). Its pages are kept in eight chapters ({@link Chapter}):
 * a cloth tab each down the fore-edge, the open chapter's pages along the top, and every page one click from every other
 * by the tab's fan ({@link LedgerBook}, which draws the book). It stays the full-screen menu Ian chose over the held
 * book on 2026-12-01 (#1503: too many bookmarks, text spilling off the pages, too much prose). A page shows only once it
 * has something on it (Skills once you train one, Fish once you land one, and so on), so an early Ledger
 * is short. The Advancements page is the progression tree, drawn in the book ({@link AdvancementsPage}); the advancements
 * key and the pause menu's button open it, and there is no other tree screen ({@code docs/progression/advancements.md}).
 * The game's settings are the last chapter ({@link SettingsPages}), and the pause menu's and title screen's Options open on them. The
 * scroll wheel, the arrow keys and the pages' lower corners step through the pages.
 *
 * <p>The book is laid out on a canvas of about {@link #CANVAS_W} x {@link #CANVAS_H} at any GUI scale, drawn in whole
 * screen pixels so the ink stays sharp, and each column is as wide as the screen allows up to {@link #MAX_COL}; pages
 * read that width from {@link #pageW()}. Everything a page draws is clipped to the paper. Tooltips are drawn afterwards
 * at the screen's own size. Each page lives in its own class ({@link DiaryPage}, {@link SelfPage}, {@link GrowthPage}, {@link SkillPages},
 * {@link MealsPage}, {@link HomePage}, {@link BodyPage}, {@link PlacesPage}, {@link BrewsPage}, {@link ChartSpread},
 * {@link HistorySpread}, {@link TonguesSpread}, {@link MarksPage}, {@link LibraryPage}, {@link WorksPage}, {@link BestiaryPage}, {@link SpecimenPage}, {@link SettingsPages}).
 * Other mods add pages through {@link LedgerPages} (the {@code ADDED_*} spreads).
 */
public final class LedgerScreen extends Screen {
    // The UI kit: brass, parchment, ink, and Resonance blue for what grows.
    static final int BRASS = 0xFFB8913E, BRASS_DARK = 0xFF7A5A22;
    public static final int PAPER = 0xFFEADCB8, PAPER_SHADE = 0xFFD9C79E, PAPER_EDGE = 0xFFC8B488;
    public static final int INK = 0xFF3A2A1A, FADED = 0xFF8C785A, RED_INK = 0xFF8A2A1A, GOLD = 0xFFA8781A, RESONANT = 0xFF3F7FB8;
    /** The canvas the Ledger lays itself out on, near enough at any GUI scale. */
    static final int CANVAS_W = 640, CANVAS_H = 360;
    /** The widest a column writes, so lines stay readable on a wide screen. */
    static final int MAX_COL = 300;

    /** A column's width plus the 6 its pages keep as margin, set by each layout; 142 was the old book page. */
    private static int pageW = 142;
    /** How wide a tooltip line runs before it folds, in screen pixels. */
    private static final int TIP_W = 220;

    /** The width of a page's column plus 6: pages write in {@code pageW() - 6} ({@link LedgerCtx#w()}). */
    public static int pageW() { return pageW; }

    /** The journal's chapters, in tab order; {@code cloth} colours the tab. */
    enum Chapter {
        DIARY(0xFF8A2A22), SELF(0xFF5A3A7A), HOME(0xFF7A4A2A), SKILLS(0xFF9A6A2A), WORLD(0xFF2A4A6A), NATURE(0xFF3E6A2A),
        CRAFT(0xFF6A3A5A), SETTINGS(0xFF5A5A62);

        final int cloth;
        /** The page last open in this chapter, where its tab opens. */
        private Spread last;

        Chapter(int cloth) { this.cloth = cloth; }

        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** The pages in the order they turn, each in its chapter. */
    enum Spread {
        DIARY(Chapter.DIARY), GUIDES(Chapter.DIARY), TREE(Chapter.DIARY), LAST_PAGE(Chapter.DIARY),
        SELF(Chapter.SELF), DRAFT(Chapter.SELF), BODY(Chapter.SELF), COMPANY(Chapter.SELF), REALM(Chapter.SELF),
        HOME(Chapter.HOME), MEALS(Chapter.HOME), MULTIBLOCKS(Chapter.HOME), WORKS(Chapter.HOME),
        SKILLS(Chapter.SKILLS), FORMS(Chapter.SKILLS),
        PLACES(Chapter.WORLD), ADDED_TOWNS(Chapter.WORLD), HISTORY(Chapter.WORLD), TONGUES(Chapter.WORLD), LIBRARY(Chapter.WORLD), WANTED(Chapter.WORLD), ADDED_WORLD(Chapter.WORLD),
        BESTIARY(Chapter.NATURE), HERBARIUM(Chapter.NATURE), LAPIDARY(Chapter.NATURE), FISHING(Chapter.NATURE), ADDED_NATURE(Chapter.NATURE),
        PROCESSES(Chapter.CRAFT), RESEARCH(Chapter.CRAFT), CATALOGUE(Chapter.CRAFT), RECIPES(Chapter.CRAFT), PLAN(Chapter.CRAFT), BREWS(Chapter.CRAFT), CHART(Chapter.CRAFT), MARKS(Chapter.CRAFT),
        SOUND(Chapter.SETTINGS), SIGHT(Chapter.SETTINGS), VIDEO(Chapter.SETTINGS), PACKS(Chapter.SETTINGS), KEYS(Chapter.SETTINGS),
        CHAT(Chapter.SETTINGS), COMFORT(Chapter.SETTINGS), EXTRAS(Chapter.SETTINGS), GAME(Chapter.SETTINGS);

        final Chapter chapter;

        Spread(Chapter chapter) { this.chapter = chapter; }

        /** One of the game's settings pages. */
        boolean settings() { return chapter == Chapter.SETTINGS; }

        /** A page of things to look up ({@link ThingPage}). */
        boolean things() { return this == CATALOGUE || this == RECIPES || this == PLAN; }

        /** A plate across both pages, beside its narrow list. */
        boolean plate() { return this == BESTIARY || this == HERBARIUM || this == LAPIDARY; }
    }

    private record Hotspot(int x, int y, int w, int h, Runnable click, List<Component> tip) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    /** The last page open, and the last settings page (where the pause menu's Options opens). */
    static Spread lastSpread = Spread.DIARY, lastSettings = Spread.SOUND;

    private LedgerView view;
    private Spread spread = lastSpread;
    /** The skill whose page is open, or null for the list of them. */
    private Skill open;
    final DiaryPage diaryPage = new DiaryPage();
    private final SelfPage selfPage = new SelfPage();
    private final BestiaryPage bestiaryPage = new BestiaryPage();
    private final SpecimenPage herbarium = new SpecimenPage(Specimen.Book.HERBARIUM), lapidary = new SpecimenPage(Specimen.Book.LAPIDARY);
    private final GrowthPage growthPage = new GrowthPage();
    private final SkillPages skillPages = new SkillPages();
    private PlacesPage placesPage;
    private FishGallery fishGallery;
    private LibraryPage libraryPage;
    private GuidesPage guides;
    private LedgerFilm.Library sceneIndex;
    private LedgerFilm film;
    private Spread returnPage;
    private BrewsPage brewsPage;
    private ProcessesPage processesPage;
    private ResearchSpread researchSpread;
    private MarksPage marksPage;
    private AdvancementsPage advancementsPage;
    final MultiblocksPage multiblocks = new MultiblocksPage();
    private final WorksPage worksPage = new WorksPage();
    private ChartSpread chartSpread;
    private HistorySpread historySpread;
    private final RealmSpread realmSpread = new RealmSpread();
    private final CataloguePage cataloguePage = new CataloguePage(this);
    private final RecipesPage recipesPage = new RecipesPage(this);
    private final PlanPage planPage = new PlanPage(this);
    private final SettingsPages settings = new SettingsPages();
    /** The screen the Ledger was opened over (the pause menu, a container), back to it on close; null when opened in play. */
    private Screen parent;
    /** The cover, pages and tabs, laid out by {@link #init}; and where its two columns begin, in canvas units. */
    private LedgerBook book;
    private int lx, rx;
    /** Screen units per canvas unit, snapped to whole screen pixels. */
    private float k = 1f;
    private final List<Hotspot> hotspots = new ArrayList<>();
    private final BestiaryPage.Hot hotspot = this::hot;
    private final java.util.function.BiConsumer<Ledger.Action, String> action = this::send;
    private final java.util.function.Consumer<Skill> skillLink = this::toSkill;
    private final java.util.function.Consumer<String> readBook = id -> send(Ledger.Action.READ_BOOK, id);
    private BestiaryPage.Links natureLinks;

    LedgerScreen(LedgerView view) {
        super(Component.translatable("exile_core.ledger.title"));
        this.view = view;
    }

    void update(LedgerView v) {
        this.view = v;
        diaryPage.refresh();
        natureLinks = null;
    }

    // Settings and ordinary book reads do not need the other spreads or their search indexes.
    private ChartSpread chartSpread() {
        if (chartSpread == null) chartSpread = new ChartSpread();
        return chartSpread;
    }

    private HistorySpread historySpread() {
        if (historySpread == null) historySpread = new HistorySpread();
        return historySpread;
    }

    private FishGallery fishGallery() {
        if (fishGallery == null) fishGallery = new FishGallery();
        return fishGallery;
    }

    private BrewsPage brewsPage() {
        if (brewsPage == null) brewsPage = new BrewsPage();
        return brewsPage;
    }

    private AdvancementsPage advancementsPage() {
        if (advancementsPage == null) advancementsPage = new AdvancementsPage(family -> {
            turnTo(Spread.MULTIBLOCKS, null);
            multiblocks.openFamily(family);
            returnPage = Spread.TREE;
        });
        return advancementsPage;
    }

    void reloadGuides() {
        stopFilm();
        sceneIndex = null;
        guides = null;
        if (advancementsPage != null) advancementsPage.reload();
        diaryPage.refresh();
    }

    void watch(LedgerFilm.Request request) {
        if (search() != null) search().focus(false);
        stopFilm();
        hotspots.clear();
        film = new LedgerFilm(this::findScene, request, this::stopFilm);
    }

    LedgerFilm.Library sceneLibrary() {
        if (!net.neoforged.fml.ModList.get().isLoaded("ponder")) throw new IllegalStateException("Ponder unavailable");
        if (sceneIndex == null) sceneIndex = new com.cybersicilian.exile_core.compat.ponder.JournalPonder();
        return sceneIndex;
    }

    private LedgerFilm.Clip findScene(LedgerFilm.Request request) {
        return sceneLibrary().find(request);
    }

    private void stopFilm() {
        if (film == null) return;
        film.release();
        film = null;
        hotspots.clear();
    }

    @Override
    public void tick() {
        super.tick();
        if (film != null) film.tick();
    }

    @Override
    public void removed() {
        stopFilm();
        sceneIndex = null;
        super.removed();
    }

    private GuidesPage guides() {
        if (guides == null) guides = new GuidesPage(this);
        return guides;
    }

    private ProcessesPage processesPage() {
        if (processesPage == null) processesPage = new ProcessesPage();
        return processesPage;
    }

    private LibraryPage libraryPage() {
        if (libraryPage == null) libraryPage = new LibraryPage();
        return libraryPage;
    }

    private ResearchSpread researchSpread() {
        if (researchSpread == null) researchSpread = new ResearchSpread();
        return researchSpread;
    }

    private MarksPage marksPage() {
        if (marksPage == null) marksPage = new MarksPage();
        return marksPage;
    }

    private PlacesPage placesPage() {
        if (placesPage == null) placesPage = new PlacesPage();
        return placesPage;
    }


    /** The Ledger open on its settings, from {@code parent} (the pause menu) and back to it on close. */
    static LedgerScreen settings(Screen parent) {
        LedgerScreen s = new LedgerScreen(LedgerClient.latest);
        s.spread = lastSettings;
        s.parent = parent;
        return s;
    }

    /** The Ledger open over another screen, and back to it on close. */
    static LedgerScreen over(@Nullable Screen parent) {
        LedgerScreen s = new LedgerScreen(LedgerClient.latest);
        s.parent = parent;
        return s;
    }

    @Nullable
    Screen parent() { return parent; }

    /** Opens what makes a thing, or what it makes. */
    void recipes(Thing t, Look look) {
        Jotter.look(t);
        recipes(RecipeView.of(t, look));
    }

    void recipes(List<PageKind> kinds) { recipes(RecipeView.of(kinds)); }

    void recipes(PageKind kind, List<Leaf> leaves) { recipes(RecipeView.of(kind, leaves)); }

    private void recipes(RecipeView view) {
        recipesPage.show(view);
        turnTo(Spread.RECIPES, null);
    }

    /** The open page when it is one of things, else null. */
    @Nullable
    ThingPage things() {
        return switch (spread) {
            case CATALOGUE -> cataloguePage;
            case RECIPES -> recipesPage;
            case PLAN -> planPage;
            default -> null;
        };
    }

    /** The thing under the mouse, or null. */
    @Nullable
    Thing thingUnder() { return film != null || things() == null ? null : things().under(mouseX(), mouseY()); }

    private double mouseX() { return minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth() / k; }

    private double mouseY() { return minecraft.mouseHandler.ypos() * height / minecraft.getWindow().getScreenHeight() / k; }

    @Override
    protected void init() {
        float fit = Math.min(width / (float) CANVAS_W, height / (float) CANVAS_H);
        double gui = minecraft.getWindow().getGuiScale();
        float crisp = (float) (Math.floor(fit * gui) / gui);   // whole screen pixels per canvas pixel keep the ink sharp
        k = crisp > 0 ? crisp : fit;
        multiblocks.cancelDrag();
        if (advancementsPage != null) advancementsPage.resetInput();
        book = new LedgerBook(this, font);
        pageW = book.layout((int) (width / k), (int) (height / k)) + 6;
        lx = book.lx;
        rx = book.rx;
    }

    @Override
    public boolean isPauseScreen() { return parent instanceof PauseScreen; }   // from the pause menu the game stays paused

    /** The world dims behind the Ledger (the title screen's panorama, opened from there); the game keeps running unless it came from the pause menu. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (minecraft != null && minecraft.level == null) renderPanorama(g, partialTick);
        g.fill(0, 0, width, height, 0xB0100A06);
    }

    /** No world yet (opened from the title screen): only the settings are written in the book. */
    private boolean settingsOnly() { return minecraft == null || minecraft.player == null; }

    @Override
    public void onClose() {
        settings.closed();
        if (spread.settings()) lastSettings = spread;
        else lastSpread = spread;
        if (parent != null && minecraft != null) minecraft.setScreen(parent);
        else super.onClose();
    }

    // ---- Shared helpers --------------------------------------------------------------------------------------

    static ResourceLocation sprite(String name) { return ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/" + name); }

    private void hot(int x, int y, int w, int h, Runnable click, List<Component> tip) { hotspots.add(new Hotspot(x, y, w, h, click, tip)); }

    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    static String num(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

    static String mult(double v) { return String.format(Locale.ROOT, "×%.2f", v); }

    private void send(Ledger.Action a, String arg) { PacketDistributor.sendToServer(new Ledger.Act(a, arg)); }

    static int darker(int c) {
        int r = (c >> 16 & 0xFF) * 3 / 4, gr = (c >> 8 & 0xFF) * 3 / 4, b = (c & 0xFF) * 3 / 4;
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    // ---- Drawing ---------------------------------------------------------------------------------------------

    /** The Ledger is drawn at {@link #k} times the canvas; everything inside works in canvas units. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().scale(k, k, 1f);
        List<Component> tip = ledger(g, (int) (mouseX / k), (int) (mouseY / k), partialTick);
        g.pose().popPose();
        if (tip != null && !tip.isEmpty()) g.renderTooltip(font, wrapTip(tip), mouseX, mouseY);
        else if (film == null && things() != null && !book.hover((int) (mouseX / k), (int) (mouseY / k))) things().tip(g, font, mouseX / k, mouseY / k, mouseX, mouseY);
        if (film == null && spread.things() && !settingsOnly() && JeiHold.waiting()) readingNote(g);
    }

    /** The first Craft spread of a session reads the other recipe books (#3009): this frame says so before the wait. */
    private void readingNote(GuiGraphics g) {
        Component note = tr("reading_recipes");
        int w = font.width(note) + 12, cx = book.centreX(), cy = book.centreY();
        g.pose().pushPose();
        g.pose().scale(k, k, 1f);
        g.pose().translate(0, 0, 400);
        g.fill(cx - w / 2, cy - 9, cx + w / 2, cy + 9, 0xE0201810);
        g.drawCenteredString(font, note, cx, cy - 4, 0xFFE8DCC0);
        g.pose().popPose();
        JeiHold.ask();
    }

    /** A tooltip's lines folded at {@link #TIP_W}, so a page's explanations can live in its tooltips (#1412). */
    private List<FormattedCharSequence> wrapTip(List<Component> tip) {
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component line : tip) {
            List<FormattedCharSequence> split = font.split(line, TIP_W);
            if (split.isEmpty()) out.add(FormattedCharSequence.EMPTY);
            else out.addAll(split);
        }
        return out;
    }

    /** Draws the book and the open page, and returns the tooltip under the mouse (drawn afterwards, unscaled). */
    private List<Component> ledger(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hotspots.clear();
        int overX = mouseX, overY = mouseY;
        if (book.hover(mouseX, mouseY)) mouseX = mouseY = -1;   // a fan covers the page: the page has no mouse
        book.draw(g, spread, pageNumber(), hotspot);
        int top = book.top, bottom = book.bottom;
        if (view == null && !spread.settings() && !spread.things()) {
            g.drawCenteredString(font, tr("opening"), book.centreX(), book.centreY(), FADED);
            return null;
        }
        book.clip(g, k);
        LedgerCtx c = new LedgerCtx(g, font, view, lx, rx, top, bottom, mouseX, mouseY, hotspot, action);
        if (film != null) film.draw(c, partialTick);
        else switch (spread) {
            case GUIDES -> guides().draw(c);
            case DIARY -> diaryPage.draw(c, () -> turnTo(Spread.PLACES, null));
            case SELF -> selfPage.draw(c, () -> turnTo(Spread.DRAFT, null), skillLink);
            case DRAFT -> growthPage.draw(c, skillLink);
            case SKILLS -> {
                if (open != null) skillPages.skill(c, open, () -> turnTo(Spread.SKILLS, null));
                else skillPages.list(c, skillLink);
            }
            case FORMS -> {   // a form's trees on their own spread, only while in the form (#1110)
                if (open != null) skillPages.skill(c, open, () -> turnTo(Spread.FORMS, null));
                else skillPages.forms(c, skillLink);
            }
            case MEALS -> MealsPage.draw(c);
            case HOME -> HomePage.draw(c);
            case MULTIBLOCKS -> multiblocks.draw(c);
            case WORKS -> worksPage.draw(c);
            case BODY -> BodyPage.draw(c);
            case COMPANY -> CompanySpread.draw(c);
            case REALM -> realmSpread.draw(c);
            case PLACES -> placesPage().draw(c);
            case FISHING -> fishGallery().draw(c, this::toBestiary);
            case CATALOGUE, RECIPES, PLAN -> things().draw(c);
            case BREWS -> brewsPage().draw(g, font, lx, rx, top, bottom, hotspot, action);
            case PROCESSES -> processesPage().draw(c);
            case RESEARCH -> researchSpread().draw(c);
            case MARKS -> marksPage().draw(c);
            case CHART -> chartSpread().draw(g, font, lx, rx, top, bottom, hotspot);
            case HISTORY -> historySpread().draw(c);
            case TONGUES -> TonguesSpread.draw(c);
            case LIBRARY -> libraryPage().draw(g, font, view.library(), lx, rx, top, bottom, hotspot, readBook);
            case WANTED -> WantedSpread.draw(c);
            case BESTIARY -> bestiaryPage.draw(g, font, view.bestiary(), lx, rx + pageW - 6, top, bottom, hotspot, links());
            case HERBARIUM -> herbarium.draw(g, font, view.specimens(), lx, rx + pageW - 6, top, bottom, hotspot, links());
            case LAPIDARY -> lapidary.draw(g, font, view.specimens(), lx, rx + pageW - 6, top, bottom, hotspot, links());
            case SOUND, SIGHT, VIDEO, PACKS, KEYS, CHAT, COMFORT, EXTRAS, GAME -> settings.draw(c, spread);
            case ADDED_NATURE, ADDED_WORLD, ADDED_TOWNS -> LedgerPages.draw(spread, c);
            case TREE -> advancementsPage().draw(c);
            case LAST_PAGE -> LastPageSpread.draw(c);
        }
        g.disableScissor();
        if (film == null && spread == Spread.TREE) advancementsPage().edge.draw(c);
        if (film == null && returnPage != null) {
            Spread target = returnPage;
            String back = "↶ " + label(target).getString();
            int x = rx + 2, y = bottom + 2;
            if (font.width(back) > LedgerCtx.w() / 2 - 22) back = "↶";
            g.drawString(font, back, x, y, RED_INK, false);
            hotspot.add(x - 1, y - 1, font.width(back) + 3, 11, () -> turnTo(target, null),
                    List.of(tr(target == Spread.TREE ? "advancements.back_to_step" : "guides.return")));
        }
        Hotspot under = under(overX, overY);
        if (under != null && under.click != null && under.y >= top && under.y + under.h <= bottom + 2) {   // the page's, not the book's
            g.fill(under.x, under.y + under.h - 1, under.x + under.w, under.y + under.h, 0x553A2A1A);
        }
        book.drawOver(g, waiting(Spread.DRAFT), mouseX, mouseY, hotspot, () -> turnTo(Spread.DRAFT, null), () -> turn(-1), () -> turn(1));
        under = under(overX, overY);
        return under == null ? null : under.tip;
    }

    /** What else of the Ledger a nature page leads to. */
    private BestiaryPage.Links links() {
        if (natureLinks == null) natureLinks = new BestiaryPage.Links(view.library(), view.skills().stream().map(LedgerView.SkillPage::skill).toList(),
                readBook, skillLink);
        return natureLinks;
    }

    private Hotspot under(int x, int y) {
        for (Hotspot spot : hotspots) if (spot.in(x, y)) return spot;
        return null;
    }

    // ---- Chapters and pages ----------------------------------------------------------------------------------

    static Component label(Chapter ch) { return tr("chapter." + ch.id()); }

    static Component label(Spread s) {
        if (s == Spread.MULTIBLOCKS && MultiblocksPage.unlocked()) {
            var title = tr("tab.blueprint");
            return LedgerClient.blueprints.offers().isEmpty() ? title : title.copy().append(" ◆");
        }
        LedgerPages.Page added = LedgerPages.in(s);
        return added != null ? added.label() : tr("tab." + s.name().toLowerCase(Locale.ROOT));
    }

    /** What a page's tab says on hover: the Tree names its own key. */
    List<Component> tip(Spread s) {
        return s == Spread.TREE ? List.of(tr("tree", minecraft.options.keyAdvancements.getTranslatedKeyMessage())) : null;
    }

    /** A chapter's pages that show, in order. */
    List<Spread> pages(Chapter ch) { return Arrays.stream(Spread.values()).filter(s -> s.chapter == ch && shown(s)).toList(); }

    /** Whether a chapter's tab shows: one of its pages does. */
    boolean shown(Chapter ch) { return !pages(ch).isEmpty(); }

    boolean waiting(Chapter ch) { return pages(ch).stream().anyMatch(this::waiting); }

    /** Opens a chapter where something waits to be read, else at the page it was left on, else at its first. */
    void open(Chapter ch) {
        List<Spread> pages = pages(ch);
        Spread to = pages.stream().filter(this::waiting).findFirst().orElse(spread.chapter == ch ? spread : pages.contains(ch.last) ? ch.last : pages.get(0));
        turnTo(to, null);
    }

    /** The left page's number: the pages that show are counted from the front. */
    private int pageNumber() {
        int n = 1;
        for (Spread s : Spread.values()) {
            if (s == spread) break;
            if (shown(s)) n += 2;
        }
        return n;
    }

    /** Whether a page shows: the open one always, the rest once there is something on them. */
    boolean shown(Spread s) {
        if (s == spread || s.settings()) return true;
        if (settingsOnly()) return false;
        if (s.things()) return s != Spread.RECIPES || RecipesPage.any();
        if (view == null) return s.chapter.ordinal() <= Chapter.HOME.ordinal();
        return switch (s) {
            case SKILLS -> view.skills().stream().anyMatch(p -> !p.form());
            case FORMS -> view.skills().stream().anyMatch(LedgerView.SkillPage::form);
            case PLACES -> !view.places().isEmpty();
            // the Bestiary, Herbarium and Lapidary always show: empty, they say how to fill them
            case FISHING -> !FishingPage.latest.caught().isEmpty();
            case LIBRARY -> !view.library().isEmpty();
            case WANTED -> WantedPage.latest.any();
            case HISTORY -> !HistoryPage.latest.rows().isEmpty();
            case TONGUES -> !TonguesPage.latest.rows().isEmpty();
            case REALM -> RealmPage.latest.any();
            case BREWS -> !RememberedBrews.latest.all().isEmpty();
            case WORKS -> WorksPage.any();
            case RESEARCH -> ResearchPage.latest.any();
            case CHART -> ChartPage.latest.squares().values().stream().anyMatch(q -> q != ElementChart.Square.EMPTY);
            case ADDED_NATURE, ADDED_WORLD, ADDED_TOWNS -> LedgerPages.shown(s);
            case LAST_PAGE -> LastPage.latest.written();
            default -> true;
        };
    }

    /** Whether a page wants reading: a choice waiting on Growth, an unread note or place. */
    boolean waiting(Spread s) {
        return switch (s) {
            case DRAFT -> view != null && view.character().drafts() > 0;
            case DIARY -> LedgerHud.notesUnread;
            case MULTIBLOCKS -> MultiblocksPage.unlocked() && !LedgerClient.blueprints.offers().isEmpty();
            case PLACES -> LedgerHud.placesUnread;
            default -> false;
        };
    }

    /** A direct cross-reference can be retraced without losing the reader's page or either search. */
    void followGuide(Runnable action) {
        action.run();
        returnPage = spread == Spread.GUIDES ? null : Spread.GUIDES;
    }

    void turnTo(Spread s, Skill skill) {
        stopFilm();
        if (s == spread && skill == open) return;
        returnPage = null;
        multiblocks.cancelDrag();
        if (advancementsPage != null) advancementsPage.resetInput();
        settings.turned();
        if (s != spread) book.turned(s.ordinal() > spread.ordinal());
        spread = s;
        s.chapter.last = s;
        open = skill;
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    // ---- Input -----------------------------------------------------------------------------------------------

    /** Opens the Bestiary at a creature's page (the fish gallery's link, #2709). */
    void toBestiary(String entity) {
        bestiaryPage.show(entity);
        turnTo(Spread.BESTIARY, null);
    }

    /** Opens a skill's page. */
    private void toSkill(Skill skill) {
        LedgerView.SkillPage p = view == null ? null : view.skill(skill);
        turnTo(p != null && p.form() ? Spread.FORMS : Spread.SKILLS, skill);
    }

    public boolean viewingBlueprints() { return spread == Spread.MULTIBLOCKS; }

    /** The open page's search line; null on a page that is not a list. */
    private ListSearch<?> search() {
        if (film != null) return null;
        return switch (spread) {
            case SKILLS -> open == null ? skillPages.search : null;
            case FORMS -> null;
            case BESTIARY -> bestiaryPage.search;
            case HERBARIUM -> herbarium.search;
            case LAPIDARY -> lapidary.search;
            case PLACES -> placesPage().search;
            case FISHING -> fishGallery().search;
            case LIBRARY -> libraryPage().search;
            case DIARY -> diaryPage.search();
            case GUIDES -> guides().activeSearch();
            case TREE -> advancementsPage().search;
            case CATALOGUE -> CataloguePage.search();
            case BREWS -> brewsPage().search;
            case PROCESSES -> processesPage().search;
            case RESEARCH -> researchSpread().search;
            case HISTORY -> historySpread().search;
            case MULTIBLOCKS -> multiblocks.activeSearch();
            case WORKS -> worksPage.search;
            case HOME -> HomePage.SEARCH;
            case ADDED_NATURE, ADDED_WORLD, ADDED_TOWNS -> LedgerPages.search(spread);
            default -> settings.search(spread);
        };
    }

    @Override
    public boolean mouseClicked(double screenX, double screenY, int button) {
        double mouseX = screenX / k, mouseY = screenY / k;
        Hotspot hit = under((int) mouseX, (int) mouseY);
        if (film != null) {
            if (button == 1) stopFilm();
            else if (button == 0 && hit != null && hit.click != null) hit.click.run();
            return true;
        }
        // The small station play mark sits on an item. Give that corner priority over recipe lookup.
        if (button == 0 && hit != null && hit.click instanceof WatchMark watch) {
            watch.run();
            return true;
        }
        ListSearch<?> search = search();
        if (spread == Spread.TREE) advancementsPage().resetInput();
        if (search != null) search.focus(false);   // a click on the line takes it back
        if (spread == Spread.MULTIBLOCKS && multiblocks.viewport() != null
                && !book.hover((int) mouseX, (int) mouseY) && multiblocks.viewport().press(mouseX, mouseY, button)) return true;
        if (spread == Spread.TREE && button == 0 && !book.hover((int) mouseX, (int) mouseY)
                && advancementsPage().camera.press(mouseX, mouseY)) return true;
        if (spread.settings() && settings.mouseClicked(spread, mouseX, mouseY, button)) return true;
        if (things() != null && !book.hover((int) mouseX, (int) mouseY) && things().clicked(mouseX, mouseY, button)) return true;
        if (button == 1 && open != null) {   // right-click closes a skill's page, back to the list
            turnTo(spread, null);
            return true;
        }
        for (Hotspot h : List.copyOf(hotspots)) {
            if (h.click != null && h.in(mouseX, mouseY)) {
                h.click.run();
                return true;
            }
        }
        return super.mouseClicked(screenX, screenY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (film != null) return true;
        if (spread == Spread.REALM && realmSpread.scroll(mouseX / k, mouseY / k, scrollY)) return true;
        ListSearch<?> search = search();
        if (spread == Spread.MULTIBLOCKS && mouseX / k >= rx && !book.hover((int) (mouseX / k), (int) (mouseY / k))) {
            // Some trackpads report a shifted vertical wheel on the horizontal axis.
            boolean shift = hasShiftDown();
            double delta = shift && scrollY == 0 && multiblocks.viewport() != null ? scrollX : scrollY;
            if (multiblocks.scroll(mouseX / k, mouseY / k, delta, shift)) return true;
        }
        if (spread == Spread.TREE && !book.hover((int) (mouseX / k), (int) (mouseY / k))
                && advancementsPage().scroll(mouseX / k, mouseY / k, scrollY)) return true;
        if (spread == Spread.GUIDES && guides().scroll(mouseX / k, mouseY / k, scrollY)) return true;
        if (search != null && search.scrolled(mouseX / k, mouseY / k, scrollY)) return true;
        if (things() != null && things().scrolled(mouseX / k, mouseY / k, scrollY)) return true;
        if (spread == Spread.DRAFT && growthPage.scrolled(mouseX / k, mouseY / k, scrollY)) return true;
        if (LedgerPages.scrolled(spread, mouseX / k, mouseY / k, scrollY)) return true;
        turn(scrollY < 0 ? 1 : -1);
        return true;
    }

    /** Steps to the next or previous page showing. */
    private void turn(int dir) {
        if (search() != null) search().focus(false);
        int n = Spread.values().length;
        Spread next = spread;
        for (int i = 0; i < n; i++) {
            next = Spread.values()[Math.floorMod(next.ordinal() + dir, n)];
            if (shown(next)) break;
        }
        turnTo(next, null);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (film != null) return true;
        if (spread == Spread.MULTIBLOCKS && multiblocks.viewport() != null
                && multiblocks.viewport().move(mouseX / k, mouseY / k, button)) return true;
        return settings.mouseDragged(mouseX / k, mouseY / k, dragX / k, dragY / k)
                || LedgerPages.dragged(spread, mouseX / k, mouseY / k, dragX / k, dragY / k)
                || spread == Spread.TREE && button == 0 && advancementsPage().camera.move(mouseX / k, mouseY / k)
                || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (spread == Spread.MULTIBLOCKS && multiblocks.viewport() != null && multiblocks.viewport().release(button)) return true;
        if (spread == Spread.TREE && button == 0 && advancementsPage().release(mouseX / k, mouseY / k)) return true;
        return settings.mouseReleased(mouseX / k, mouseY / k) || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return settings.keyReleased(spread, keyCode, scanCode) || super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        ListSearch<?> search = search();
        return settings.charTyped(spread) || search != null && search.charTyped(ch, modifiers) || super.charTyped(ch, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (film != null) {
            if (!film.key(keyCode) && (LedgerClient.OPEN.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)))
                onClose();
            return true;
        }
        if (settings.keyPressed(spread, keyCode, scanCode)) return true;
        if (spread == Spread.DIARY && diaryPage.key(keyCode)) return true;
        if (spread == Spread.REALM && realmSpread.key(keyCode)) return true;
        if (spread == Spread.TREE && advancementsPage().key(keyCode)) return true;
        if (spread == Spread.GUIDES && guides().key(keyCode, scanCode, modifiers)) return true;
        ListSearch<?> search = search();
        if (spread != Spread.GUIDES && search != null && search.keyPressed(keyCode, scanCode, modifiers)) return true;
        if (returnPage != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            turnTo(returnPage, null);
            return true;
        }
        if (things() != null && things().key(keyCode, scanCode, mouseX(), mouseY())) return true;
        if (LedgerClient.OPEN.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (!settingsOnly() && minecraft.options.keyAdvancements.matches(keyCode, scanCode)) {   // the advancements key: to the tree, and shut from it
            if (spread == Spread.TREE) onClose();
            else turnTo(Spread.TREE, null);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_S || keyCode == GLFW.GLFW_KEY_D) { turn(1); return true; }
        if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_W || keyCode == GLFW.GLFW_KEY_A) { turn(-1); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
