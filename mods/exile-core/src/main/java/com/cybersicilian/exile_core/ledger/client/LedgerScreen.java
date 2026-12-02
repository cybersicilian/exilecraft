package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.ledger.ChartPage;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import com.cybersicilian.exile_core.ledger.TonguesPage;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger (#51; Design tab: the Ledger holds every progression surface), a full-screen menu since #1503 (Ian,
 * 2026-12-01, chose it over the held book: too many bookmarks, text spilling off the pages, too much prose). The world
 * dims behind it. A leather sidebar on the left lists every page under its group (You, Skills, Found, Crafts,
 * Settings), one click to any of them, and a parchment panel fills the rest in two columns. A page shows in the sidebar
 * only once it has something on it (a skill area once you train a skill there, Fish once you land one, and so on), so
 * an early Ledger is short. The Tree opens the advancement tree, where progression is recorded
 * ({@code docs/progression/advancements.md}). The game's settings are pages of their own ({@link SettingsPages}), and
 * the pause menu's Options opens on them. The scroll wheel and the arrow keys step through the pages.
 *
 * <p>The panel is laid out on a canvas of about {@link #CANVAS_W} x {@link #CANVAS_H} at any GUI scale, drawn in whole
 * screen pixels so the ink stays sharp, and each column is as wide as the screen allows up to {@link #MAX_COL}; pages
 * read that width from {@link #pageW()}. Everything a page draws is clipped to the panel. Tooltips are drawn afterwards
 * at the screen's own size. Each page lives in its own class ({@link SelfPage}, {@link SkillPages}, {@link MealsPage},
 * {@link HomePage}, {@link BodyPage}, {@link LogPages}, {@link BrewsPage}, {@link ChartSpread}, {@link HistorySpread}, {@link TonguesSpread}, {@link LibraryPage},
 * {@link BestiaryPage}, {@link SettingsPages}).
 */
public final class LedgerScreen extends Screen {
    // The UI kit: leather, brass, parchment, ink, and Resonance blue for what grows.
    static final int LEATHER = 0xFF4A2E1C, LEATHER_DARK = 0xFF1E120A, BRASS = 0xFFB8913E, BRASS_DARK = 0xFF7A5A22;
    public static final int PAPER = 0xFFEADCB8, PAPER_SHADE = 0xFFD9C79E, PAPER_EDGE = 0xFFC8B488;
    public static final int INK = 0xFF3A2A1A, FADED = 0xFF8C785A, RED_INK = 0xFF8A2A1A, GOLD = 0xFFA8781A, RESONANT = 0xFF3F7FB8;
    /** The canvas the Ledger lays itself out on, near enough at any GUI scale. */
    static final int CANVAS_W = 640, CANVAS_H = 360;
    /** The widest a column writes, so lines stay readable on a wide screen. */
    static final int MAX_COL = 300;
    private static final int MARGIN = 8, PAD = 12, GAP = 16, HEAD_H = 13;

    /** A column's width plus the 6 its pages keep as margin, set by each layout; 142 was the old book page. */
    private static int pageW = 142;

    /** The width of a page's column plus 6: pages write in {@code pageW() - 6} ({@link LedgerCtx#w()}). */
    public static int pageW() { return pageW; }

    /** The pages in sidebar order; {@code group} sets the heading each sits under. */
    enum Spread {
        SELF(0xFF8A2A22, 0), DRAFT(0xFF5A3A7A, 0), BODY(0xFF2A4A6A, 0), MEALS(0xFFB07A2A, 0), HOME(0xFF7A4A2A, 0), TREE(0xFF3A5A52, 0),
        SETTLE(0xFF3E6A2A, 1), MAKE(0xFF9A6A2A, 1), FIGHT(0xFF6A2A3A, 1), ODD(0xFF5A5A2A, 1),
        PLACES(0xFF4A5A3A, 2), NOTES(0xFF5A4A3A, 2), BESTIARY(0xFF2A6A5A, 2), FISHING(0xFF2A5A7A, 2), LIBRARY(0xFF704F42, 2),
        HISTORY(0xFF6A4A2A, 2), TONGUES(0xFF3A4A6A, 2),
        BREWS(0xFF6A3A5A, 3), CHART(0xFF4A6A7A, 3),
        SOUND(0xFF5A4A6A, 4), SIGHT(0xFF3A5A6A, 4), KEYS(0xFF6A5A3A, 4), CHAT(0xFF4A6A4A, 4), COMFORT(0xFF6A4A4A, 4);

        static final String[] GROUPS = {"you", "skills", "found", "crafts", "settings"};

        final int cloth, group;

        Spread(int cloth, int group) {
            this.cloth = cloth;
            this.group = group;
        }

        /** One of the game's settings pages. */
        boolean settings() { return group == 4; }

        Skill.Area area() {
            return switch (this) {
                case SETTLE -> Skill.Area.SETTLE;
                case MAKE -> Skill.Area.MAKE;
                case FIGHT -> Skill.Area.FIGHT;
                case ODD -> Skill.Area.ODD;
                default -> null;
            };
        }
    }

    private record Hotspot(int x, int y, int w, int h, Runnable click, List<Component> tip) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    /** The last page open, and the last settings page (where the pause menu's Options opens). */
    static Spread lastSpread = Spread.SELF, lastSettings = Spread.SOUND;

    private LedgerView view;
    private Spread spread = lastSpread;
    /** The skill whose page is open, or null for the area's list. */
    private Skill open;
    /** The skill shown on an area's right column (hovered, or the last one hovered). */
    private Skill focus;
    private final SelfPage selfPage = new SelfPage();
    private final BestiaryPage bestiaryPage = new BestiaryPage();
    private final SkillPages skillPages = new SkillPages();
    private final LogPages logPages = new LogPages();
    private final LibraryPage libraryPage = new LibraryPage();
    private final BrewsPage brewsPage = new BrewsPage();
    private final ChartSpread chartSpread = new ChartSpread();
    private final HistorySpread historySpread = new HistorySpread();
    private final SettingsPages settings = new SettingsPages();
    /** The screen the Ledger came from (the pause menu, for Options), back to it on close; null when opened in play. */
    private Screen parent;
    /** Canvas size, sidebar width, the panel's edges and the columns, in canvas units. */
    private int vw, vh, sideW, panelX0, panelY0, panelX1, panelY1, lx, rx;
    /** Screen units per canvas unit, snapped to whole screen pixels. */
    private float k = 1f;
    private final List<Hotspot> hotspots = new ArrayList<>();

    LedgerScreen(LedgerView view) {
        super(Component.translatable("exile_core.ledger.title"));
        this.view = view;
    }

    void update(LedgerView v) { this.view = v; }

    /** The Ledger open on its settings, from {@code parent} (the pause menu) and back to it on close. */
    static LedgerScreen settings(Screen parent) {
        LedgerScreen s = new LedgerScreen(LedgerClient.latest);
        s.spread = lastSettings;
        s.parent = parent;
        return s;
    }

    @Override
    protected void init() {
        float fit = Math.min(width / (float) CANVAS_W, height / (float) CANVAS_H);
        double gui = minecraft.getWindow().getGuiScale();
        float crisp = (float) (Math.floor(fit * gui) / gui);   // whole screen pixels per canvas pixel keep the ink sharp
        k = crisp > 0 ? crisp : fit;
        vw = (int) (width / k);
        vh = (int) (height / k);
        sideW = 0;
        for (Spread s : Spread.values()) sideW = Math.max(sideW, font.width(label(s)) + 22);
        for (String g : Spread.GROUPS) sideW = Math.max(sideW, font.width(tr("group." + g)) + 12);
        panelX0 = MARGIN + sideW + 6;
        panelY0 = MARGIN;
        panelX1 = vw - MARGIN;
        panelY1 = vh - MARGIN;
        int inner = panelX1 - panelX0 - 2 * PAD;
        int col = Math.max(100, Math.min(MAX_COL, (inner - GAP) / 2));
        lx = panelX0 + PAD + Math.max(0, (inner - (2 * col + GAP)) / 2);
        rx = lx + col + GAP;
        pageW = col + 6;
    }

    @Override
    public boolean isPauseScreen() { return parent != null; }   // from the pause menu the game stays paused

    /** The world dims behind the Ledger; the game keeps running unless it came from the pause menu. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xB0100A06);
    }

    @Override
    public void onClose() {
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
        List<Component> tip = ledger(g, (int) (mouseX / k), (int) (mouseY / k));
        g.pose().popPose();
        if (tip != null && !tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    /** Draws the sidebar and the open page, and returns the tooltip under the mouse (drawn afterwards, unscaled). */
    private List<Component> ledger(GuiGraphics g, int mouseX, int mouseY) {
        hotspots.clear();
        sidebar(g, mouseX, mouseY);
        panel(g);
        int top = panelY0 + PAD, bottom = panelY1 - PAD;
        if (view == null && !spread.settings()) {
            g.drawCenteredString(font, tr("opening"), (panelX0 + panelX1) / 2, (panelY0 + panelY1) / 2, FADED);
            return null;
        }
        // the scissor works in GUI units, which the pose's scale doesn't reach
        g.enableScissor(Math.round(panelX0 * k), Math.round(panelY0 * k), Math.round(panelX1 * k), Math.round(panelY1 * k));
        LedgerCtx c = new LedgerCtx(g, font, view, lx, rx, top, bottom, mouseX, mouseY, this::hot, this::send);
        switch (spread) {
            case SELF -> selfPage.draw(c, () -> turnTo(Spread.DRAFT, null));
            case DRAFT -> skillPages.draft(c);
            case SETTLE, MAKE, FIGHT, ODD -> {
                if (open != null && open.area() == spread.area()) skillPages.skill(c, open, () -> turnTo(spread, null));
                else focus = skillPages.area(c, spread.area(), focus, s -> turnTo(spread, s));
            }
            case MEALS -> MealsPage.draw(c);
            case HOME -> HomePage.draw(c);
            case BODY -> BodyPage.draw(c);
            case PLACES -> logPages.places(c);
            case NOTES -> LogPages.notes(c);
            case FISHING -> logPages.fishing(c);
            case BREWS -> brewsPage.draw(g, font, lx, rx, top, bottom, this::hot, this::send);
            case CHART -> chartSpread.draw(g, font, lx, rx, top, bottom, this::hot);
            case HISTORY -> historySpread.draw(c);
            case TONGUES -> TonguesSpread.draw(c);
            case LIBRARY -> libraryPage.draw(g, font, view.library(), lx, rx, top, bottom, this::hot, id -> send(Ledger.Action.READ_BOOK, id));
            case BESTIARY -> bestiaryPage.draw(g, font, view.bestiary(), lx, rx + pageW - 6, top, bottom, this::hot,
                    new BestiaryPage.Links(view.library(), view.skills().stream().map(LedgerView.SkillPage::skill).toList(),
                            s -> new ItemStack(LedgerHud.ICONS.getOrDefault(s, Items.WRITABLE_BOOK)), id -> send(Ledger.Action.READ_BOOK, id), this::toSkill));
            case SOUND, SIGHT, KEYS, CHAT, COMFORT -> settings.draw(c, spread);
            case TREE -> { }
        }
        g.disableScissor();
        for (Hotspot h : hotspots) {
            if (h.in(mouseX, mouseY)) {
                if (h.click != null) g.fill(h.x, h.y + h.h - 1, h.x + h.w, h.y + h.h, 0x553A2A1A);
                return h.tip;
            }
        }
        return null;
    }

    /** The parchment panel the pages write on, with a faint rule between its two columns (the bestiary's list is narrow). */
    private void panel(GuiGraphics g) {
        g.fill(panelX0 - 1, panelY0 - 1, panelX1 + 1, panelY1 + 1, LEATHER_DARK);
        g.fill(panelX0, panelY0, panelX1, panelY1, PAPER_EDGE);
        g.fill(panelX0 + 1, panelY0 + 1, panelX1 - 1, panelY1 - 1, PAPER);
        int mid = spread == Spread.BESTIARY ? lx + BestiaryPage.LIST + GAP / 2 : rx - GAP / 2;
        g.fill(mid, panelY0 + PAD, mid + 1, panelY1 - PAD, PAPER_EDGE);
    }

    private static Component label(Spread s) { return tr("tab." + s.name().toLowerCase(Locale.ROOT)); }

    /** Whether a page shows in the sidebar: the open one always, the rest once there is something on them. */
    private boolean shown(Spread s) {
        if (s == spread || s.settings()) return true;
        if (view == null) return s.group == 0;
        return switch (s) {
            case SETTLE, MAKE, FIGHT, ODD -> view.skills().stream().anyMatch(p -> p.skill().area() == s.area());
            case PLACES -> !view.places().isEmpty();
            case NOTES -> !view.notes().isEmpty();
            case BESTIARY -> !view.bestiary().pages().isEmpty();
            case FISHING -> !FishingPage.latest.caught().isEmpty();
            case LIBRARY -> !view.library().isEmpty();
            case HISTORY -> !HistoryPage.latest.rows().isEmpty();
            case TONGUES -> !TonguesPage.latest.rows().isEmpty();
            case BREWS -> !RememberedBrews.latest.all().isEmpty();
            case CHART -> ChartPage.latest.squares().values().stream().anyMatch(q -> q != ElementChart.Square.EMPTY);
            default -> true;
        };
    }

    /** Whether a page wants reading: a choice waiting on Growth, an unread note or place. */
    private boolean waiting(Spread s) {
        return switch (s) {
            case DRAFT -> view != null && view.character().drafts() > 0;
            case NOTES -> LedgerHud.notesUnread;
            case PLACES -> LedgerHud.placesUnread;
            default -> false;
        };
    }

    /** The sidebar: each group's heading in brass, its pages under it with their cloth's colour; the open one lit. */
    private void sidebar(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = MARGIN, x1 = MARGIN + sideW, y0 = MARGIN, y1 = vh - MARGIN;
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, LEATHER_DARK);
        g.fill(x0, y0, x1, y1, LEATHER);
        List<Spread> showing = new ArrayList<>();
        for (Spread s : Spread.values()) if (shown(s)) showing.add(s);
        int heads = (int) showing.stream().mapToInt(s -> s.group).distinct().count();
        int rowH = Math.max(9, Math.min(13, (y1 - y0 - 6 - heads * HEAD_H) / Math.max(1, showing.size())));
        int y = y0 + 4, group = -1;
        for (Spread s : showing) {
            if (s.group != group) {
                group = s.group;
                g.drawString(font, tr("group." + Spread.GROUPS[group]), x0 + 5, y + 3, BRASS, false);
                y += HEAD_H;
            }
            boolean on = s == spread, hover = mouseX >= x0 && mouseX < x1 && mouseY >= y && mouseY < y + rowH;
            if (on) g.fill(x0 + 2, y, x1 - 2, y + rowH - 1, s.cloth);
            else if (hover) g.fill(x0 + 2, y, x1 - 2, y + rowH - 1, 0x22FFFFFF);
            g.fill(x0 + 5, y + 1, x0 + 7, y + rowH - 2, on ? 0xFFF4E8C8 : s.cloth);
            g.drawString(font, label(s), x0 + 11, y + (rowH - 8) / 2, on ? 0xFFF4E8C8 : 0xFFD8C8A8, false);
            if (waiting(s)) g.fill(x1 - 8, y + rowH / 2 - 2, x1 - 4, y + rowH / 2 + 2, 0xFFE8C860);
            hot(x0 + 2, y, sideW - 4, rowH - 1, () -> turnTo(s, null), s == Spread.TREE
                    ? List.of(tr("tree", minecraft.options.keyAdvancements.getTranslatedKeyMessage())) : null);
            y += rowH;
        }
    }

    void turnTo(Spread s, Skill skill) {
        if (s == Spread.TREE) {   // the record of progression is the advancement tree; back here when it closes
            if (minecraft != null && minecraft.player != null) {
                minecraft.setScreen(new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this));
            }
            return;
        }
        if (s == spread && skill == open) return;
        settings.turned();
        spread = s;
        open = skill;
        focus = skill != null ? skill : focus;
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    // ---- Input -----------------------------------------------------------------------------------------------

    /** Opens a skill's page. */
    private void toSkill(Skill skill) {
        for (Spread s : Spread.values()) if (s.area() == skill.area()) turnTo(s, skill);
    }

    /** The open page's search line; null on a page that is not a list. */
    private ListSearch<?> search() {
        return switch (spread) {
            case BESTIARY -> bestiaryPage.search;
            case PLACES -> logPages.places;
            case FISHING -> logPages.fish;
            case LIBRARY -> libraryPage.search;
            case BREWS -> brewsPage.search;
            case HISTORY -> historySpread.search;
            default -> settings.search(spread);
        };
    }

    @Override
    public boolean mouseClicked(double screenX, double screenY, int button) {
        double mouseX = screenX / k, mouseY = screenY / k;
        ListSearch<?> search = search();
        if (search != null) search.focus(false);   // a click on the line takes it back
        if (spread.settings() && settings.mouseClicked(spread, mouseX, mouseY, button)) return true;
        if (button == 1 && open != null) {   // right-click closes a skill's page, back to the area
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
        ListSearch<?> search = search();
        if (search != null && search.scrolled(mouseX / k, mouseY / k, scrollY)) return true;
        turn(scrollY < 0 ? 1 : -1);
        return true;
    }

    /** Steps to the next or previous page showing in the sidebar, passing over the Tree (a screen of its own). */
    private void turn(int dir) {
        if (search() != null) search().focus(false);
        int n = Spread.values().length;
        Spread next = spread;
        for (int i = 0; i < n; i++) {
            next = Spread.values()[Math.floorMod(next.ordinal() + dir, n)];
            if (next != Spread.TREE && shown(next)) break;
        }
        turnTo(next, null);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return settings.mouseDragged(mouseX / k, mouseY / k, dragX / k, dragY / k) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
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
        if (settings.keyPressed(spread, keyCode, scanCode)) return true;
        ListSearch<?> search = search();
        if (search != null && search.keyPressed(keyCode, scanCode, modifiers)) return true;
        if (LedgerClient.OPEN.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_S || keyCode == GLFW.GLFW_KEY_D) { turn(1); return true; }
        if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_W || keyCode == GLFW.GLFW_KEY_A) { turn(-1); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
