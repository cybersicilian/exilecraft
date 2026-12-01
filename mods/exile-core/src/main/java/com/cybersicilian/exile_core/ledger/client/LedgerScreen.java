package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.ledger.ChartPage;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.purse.client.PurseClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger, held open in front of you (#51; Design tab: the Ledger holds every progression surface). A leather
 * book with parchment pages, drawn over the world (no dimming, the game keeps running) and scaled up to fill the
 * screen in whole screen pixels, so its ink stays sharp; tooltips are drawn afterwards at the screen's own size. Cloth bookmarks down the
 * fore-edge, in four bundles (you, your skills, what you have found, your crafts), turn the spreads; the scroll wheel
 * and the arrow keys step through them. A bookmark shows only once its spread has something on it (a skill area once
 * you train a skill there, Fish once you land one, and so on), so an early book is short. One bookmark, the Tree, is
 * no spread: it opens the advancement tree, where progression is recorded ({@code docs/progression/advancements.md}).
 * The Settings bookmark turns the book over to its back, where the game's settings are written on spreads of their own
 * ({@link SettingsPages}), with their own bookmarks and one back to the Ledger; the pause menu's Options opens there.
 * Each spread's pages live in their own class ({@link SkillPages}, {@link HomePage}, {@link BodyPage}, {@link LogPages},
 * {@link BrewsPage}, {@link ChartSpread}, {@link LibraryPage}, {@link BestiaryPage}); the character and meals stay here.
 *
 * <p>Drawn with fills in the UI kit's colours until the art thread's sprites land; each surface checks for its
 * sprite first ({@code textures/gui/sprites/ledger/*.png}: cover, page_left, page_right).
 */
public final class LedgerScreen extends Screen {
    // The UI kit: leather, brass, parchment, ink, and Resonance blue for what grows.
    static final int LEATHER = 0xFF4A2E1C, LEATHER_HI = 0xFF6B4A2E, BRASS = 0xFFB8913E, BRASS_DARK = 0xFF7A5A22;
    public static final int PAPER = 0xFFEADCB8, PAPER_SHADE = 0xFFD9C79E, PAPER_EDGE = 0xFFC8B488;
    public static final int INK = 0xFF3A2A1A, FADED = 0xFF8C785A, RED_INK = 0xFF8A2A1A, GOLD = 0xFFA8781A, RESONANT = 0xFF3F7FB8;
    static final int BW = 320, BH = 200;
    public static final int PAGE_W = 142;
    /** How far a bookmark tucks under the cover, and the gap between bundles. */
    private static final int TUCK = 4, BUNDLE_GAP = 4;

    /** The spreads in bookmark order; {@code bundle} groups them down the fore-edge. */
    enum Spread {
        SELF(0xFF8A2A22, 0), DRAFT(0xFF5A3A7A, 0), BODY(0xFF2A4A6A, 0), MEALS(0xFFB07A2A, 0), HOME(0xFF7A4A2A, 0),
        SETTLE(0xFF3E6A2A, 1), MAKE(0xFF9A6A2A, 1), FIGHT(0xFF6A2A3A, 1), ODD(0xFF5A5A2A, 1),
        PLACES(0xFF4A5A3A, 2), NOTES(0xFF5A4A3A, 2), BESTIARY(0xFF2A6A5A, 2), FISHING(0xFF2A5A7A, 2), LIBRARY(0xFF704F42, 2),
        BREWS(0xFF6A3A5A, 3), CHART(0xFF4A6A7A, 3), TREE(0xFF3A5A52, 4), SETTINGS(0xFF4A4A52, 4),
        // the back of the book
        SOUND(0xFF5A4A6A, 5), SIGHT(0xFF3A5A6A, 5), KEYS(0xFF6A5A3A, 5), CHAT(0xFF4A6A4A, 5), COMFORT(0xFF6A4A4A, 5), FRONT(0xFF8A2A22, 6);

        final int cloth, bundle;

        Spread(int cloth, int bundle) {
            this.cloth = cloth;
            this.bundle = bundle;
        }

        /** On the back of the book (the settings). */
        boolean back() { return bundle >= 5; }

        /** A bookmark that opens elsewhere instead of being a spread. */
        boolean jump() { return this == TREE || this == SETTINGS || this == FRONT; }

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

    static Spread lastSpread = Spread.SELF, lastBack = Spread.SOUND;

    private LedgerView view;
    private Spread spread = lastSpread;
    /** The skill whose page is open, or null for the area's list. */
    private Skill open;
    /** The skill shown on an area's right page (hovered, or the last one hovered). */
    private Skill focus;
    private final BestiaryPage bestiaryPage = new BestiaryPage();
    private final SkillPages skillPages = new SkillPages();
    private final LibraryPage libraryPage = new LibraryPage();
    private final BrewsPage brewsPage = new BrewsPage();
    private final ChartSpread chartSpread = new ChartSpread();
    private final SettingsPages settings = new SettingsPages();
    /** The screen the book came from (the pause menu, for Options), back to it on close; null when held in play. */
    private Screen parent;
    private int left, top, ribbonW;
    /** How much larger than its drawn size the book stands, so it fills the screen (snapped to whole pixels). */
    private float k = 1f;
    private final List<Hotspot> hotspots = new ArrayList<>();

    LedgerScreen(LedgerView view) {
        super(Component.translatable("exile_core.ledger.title"));
        this.view = view;
    }

    void update(LedgerView v) { this.view = v; }

    /** The book turned over to its settings, opened from {@code parent} (the pause menu) and back to it on close. */
    static LedgerScreen settings(Screen parent) {
        LedgerScreen s = new LedgerScreen(LedgerClient.latest);
        s.spread = lastBack;
        s.parent = parent;
        return s;
    }

    @Override
    protected void init() {
        ribbonW = 0;
        for (Spread s : Spread.values()) ribbonW = Math.max(ribbonW, font.width(label(s)) + 10);
        int whole = BW + ribbonW - TUCK;
        float fit = Math.min((width - 8) / (float) whole, (height - 8) / (float) BH);
        double gui = minecraft.getWindow().getGuiScale();
        float crisp = (float) (Math.floor(fit * gui) / gui);   // whole screen pixels per book pixel keep the ink sharp
        k = crisp > 0 ? crisp : fit;
        left = Math.round((width / k - whole) / 2);
        top = Math.round((height / k - BH) / 2);
    }

    @Override
    public boolean isPauseScreen() { return parent != null; }   // from the pause menu the game stays paused

    /** The world stays in view: the book is held, not a menu over a dimmed game. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, height / 2, width, height, 0x00000000, 0x60000000);
    }

    @Override
    public void onClose() {
        if (spread.back()) lastBack = spread;
        else lastSpread = spread;
        if (parent != null && minecraft != null) minecraft.setScreen(parent);
        else super.onClose();
    }

    // ---- Drawing helpers -------------------------------------------------------------------------------------

    private static boolean has(ResourceLocation id) { return LedgerInk.has(id); }

    static ResourceLocation sprite(String name) { return ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/" + name); }

    private int lp() { return left + 12; }

    private int rp() { return left + BW / 2 + 6; }

    private int pageTop() { return top + 12; }

    private int pageBottom() { return top + BH - 12; }

    private void text(GuiGraphics g, Component c, int x, int y, int colour) { g.drawString(font, c, x, y, colour, false); }

    private void text(GuiGraphics g, String s, int x, int y, int colour) { g.drawString(font, s, x, y, colour, false); }

    private void right(GuiGraphics g, String s, int xRight, int y, int colour) { g.drawString(font, s, xRight - font.width(s), y, colour, false); }

    private int wrap(GuiGraphics g, Component c, int x, int y, int w, int colour) { return LedgerInk.wrap(g, font, c, x, y, w, colour); }

    private void header(GuiGraphics g, Component c, int x, int y) { LedgerInk.header(g, font, c, x, y); }

    private void bar(GuiGraphics g, int x, int y, int w, int h, float f, int colour) { LedgerInk.bar(g, x, y, w, h, f, colour); }

    private void hot(int x, int y, int w, int h, Runnable click, List<Component> tip) { hotspots.add(new Hotspot(x, y, w, h, click, tip)); }

    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    private static MutableComponent lit(String s) { return Component.literal(s); }

    static String num(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

    static String mult(double v) { return String.format(Locale.ROOT, "×%.2f", v); }

    private void send(Ledger.Action a, String arg) { PacketDistributor.sendToServer(new Ledger.Act(a, arg)); }

    static int darker(int c) {
        int r = (c >> 16 & 0xFF) * 3 / 4, gr = (c >> 8 & 0xFF) * 3 / 4, b = (c & 0xFF) * 3 / 4;
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    // ---- The book --------------------------------------------------------------------------------------------

    /** The book is drawn at {@link #k} times its size; everything inside works in the book's own units. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().scale(k, k, 1f);
        List<Component> tip = book(g, (int) (mouseX / k), (int) (mouseY / k));
        g.pose().popPose();
        if (tip != null && !tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    /** Draws the book and returns the tooltip under the mouse, which is drawn afterwards at the screen's own size. */
    private List<Component> book(GuiGraphics g, int mouseX, int mouseY) {
        hotspots.clear();
        cover(g);
        ribbons(g);
        if (view == null && !spread.back()) {
            g.drawCenteredString(font, tr("opening"), left + BW / 2, top + BH / 2, FADED);
            return null;
        }
        LedgerCtx c = new LedgerCtx(g, font, view, lp(), rp(), pageTop(), pageBottom(), mouseX, mouseY, this::hot, this::send);
        switch (spread) {
            case SELF -> self(g);
            case DRAFT -> skillPages.draft(c);
            case SETTLE, MAKE, FIGHT, ODD -> {
                if (open != null && open.area() == spread.area()) skillPages.skill(c, open, () -> turnTo(spread, null));
                else focus = skillPages.area(c, spread.area(), focus, s -> turnTo(spread, s));
            }
            case MEALS -> meals(g);
            case HOME -> HomePage.draw(c);
            case BODY -> BodyPage.draw(c);
            case PLACES -> LogPages.places(c);
            case NOTES -> LogPages.notes(c);
            case FISHING -> LogPages.fishing(c);
            case BREWS -> brewsPage.draw(g, font, lp(), rp(), pageTop(), pageBottom(), this::hot, this::send);
            case CHART -> chartSpread.draw(g, font, lp(), rp(), pageTop(), pageBottom(), this::hot);
            case LIBRARY -> libraryPage.draw(g, font, view.library(), lp(), rp(), pageTop(), pageBottom(), this::hot, id -> send(Ledger.Action.READ_BOOK, id));
            case BESTIARY -> bestiaryPage.draw(g, font, view.bestiary(), mouseX, mouseY, lp(), rp(), pageTop(), pageBottom(), this::hot);
            case SOUND, SIGHT, KEYS, CHAT, COMFORT -> settings.draw(c, spread);
            case TREE, SETTINGS, FRONT -> { }
        }
        for (Hotspot h : hotspots) {
            if (h.in(mouseX, mouseY)) {
                if (h.click != null) g.fill(h.x, h.y + h.h - 1, h.x + h.w, h.y + h.h, 0x553A2A1A);
                return h.tip;
            }
        }
        return null;
    }

    private void cover(GuiGraphics g) {
        if (has(sprite("cover"))) {
            g.blitSprite(sprite("cover"), left, top, BW, BH);
        } else {
            g.fill(left - 1, top - 1, left + BW + 1, top + BH + 1, 0xFF1E120A);
            g.fill(left, top, left + BW, top + BH, LEATHER);
            g.fill(left + 2, top + 2, left + BW - 2, top + 4, LEATHER_HI);
            for (int[] c : new int[][] {{0, 0}, {BW - 8, 0}, {0, BH - 8}, {BW - 8, BH - 8}}) {   // brass corners
                g.fill(left + c[0], top + c[1], left + c[0] + 8, top + c[1] + 8, BRASS_DARK);
                g.fill(left + c[0] + 1, top + c[1] + 1, left + c[0] + 7, top + c[1] + 7, BRASS);
            }
        }
        int pl = left + 7, pr = left + BW - 7, pt = top + 5, pb = top + BH - 6, mid = left + BW / 2;
        if (has(sprite("page_left")) && has(sprite("page_right"))) {
            g.blitSprite(sprite("page_left"), pl, pt, mid - pl, pb - pt);
            g.blitSprite(sprite("page_right"), mid, pt, pr - mid, pb - pt);
        } else {
            g.fill(pl, pt + 1, pr, pb + 1, PAPER_EDGE);   // the stacked page edges
            g.fill(pl + 1, pt, pr - 1, pb, PAPER);
            g.fillGradient(mid - 8, pt, mid, pb, 0x00000000, 0x30000000);   // the gutter
            g.fillGradient(mid, pt, mid + 8, pb, 0x30000000, 0x00000000);
            g.fill(mid, pt, mid + 1, pb, 0x40000000);
        }
    }

    private static Component label(Spread s) { return tr("tab." + s.name().toLowerCase(Locale.ROOT)); }

    /** Whether a spread's bookmark shows: the open one always, the rest once there is something on them. */
    private boolean shown(Spread s) {
        if (s.back() != spread.back()) return false;   // the front's bookmarks or the back's, never both
        if (s.back()) return s != Spread.FRONT || view != null;
        if (s == spread || view == null) return s == spread || s.bundle == 0 || s.bundle == 4;
        return switch (s) {
            case SETTLE, MAKE, FIGHT, ODD -> view.skills().stream().anyMatch(p -> p.skill().area() == s.area());
            case PLACES -> !view.places().isEmpty();
            case NOTES -> !view.notes().isEmpty();
            case BESTIARY -> !view.bestiary().pages().isEmpty();
            case FISHING -> !FishingPage.latest.caught().isEmpty();
            case LIBRARY -> !view.library().isEmpty();
            case BREWS -> !RememberedBrews.latest.all().isEmpty();
            case CHART -> ChartPage.latest.squares().values().stream().anyMatch(q -> q != ElementChart.Square.EMPTY);
            default -> true;
        };
    }

    /** Whether a bookmark wants reading: a choice waiting on Growth, an unread note or place. */
    private boolean waiting(Spread s) {
        return switch (s) {
            case DRAFT -> view != null && view.character().drafts() > 0;
            case NOTES -> LedgerHud.notesUnread;
            case PLACES -> LedgerHud.placesUnread;
            default -> false;
        };
    }

    /** The bookmarks down the fore-edge, one row each, bundled; the open one stands out further and brighter. */
    private void ribbons(GuiGraphics g) {
        List<Spread> showing = new ArrayList<>();
        for (Spread s : Spread.values()) if (shown(s)) showing.add(s);
        int gaps = 0;
        for (int i = 1; i < showing.size(); i++) if (showing.get(i).bundle != showing.get(i - 1).bundle) gaps++;
        int rowH = Math.max(9, Math.min(13, (BH - 12 - gaps * BUNDLE_GAP) / Math.max(1, showing.size())));
        int x0 = left + BW - TUCK, y = top + 8;
        for (int i = 0; i < showing.size(); i++) {
            Spread s = showing.get(i);
            if (i > 0 && s.bundle != showing.get(i - 1).bundle) y += BUNDLE_GAP;
            boolean on = s == spread;
            int x1 = x0 + ribbonW - (on ? 0 : 4);
            g.fill(x0, y, x1, y + rowH - 1, on ? s.cloth : darker(s.cloth));
            g.fill(x0, y, x1, y + 1, 0x30FFFFFF);
            g.fill(x1 - 3, y + rowH - 4, x1, y + rowH - 1, 0x40000000);   // the cut end's shadow
            g.drawString(font, label(s), x0 + TUCK + 3, y + (rowH - 8) / 2, on ? 0xFFF4E8C8 : 0xFFD8C8A8, false);
            if (waiting(s)) g.fill(x1 - 7, y + rowH / 2 - 2, x1 - 3, y + rowH / 2 + 2, 0xFFE8C860);
            hot(x0, y, x1 - x0, rowH - 1, () -> turnTo(s, null), s == Spread.TREE
                    ? List.of(tr("tree", minecraft.options.keyAdvancements.getTranslatedKeyMessage())) : null);
            y += rowH;
        }
    }

    void turnTo(Spread s, Skill skill) {
        if (s == Spread.SETTINGS || s == Spread.FRONT) {   // the book turned over
            turnTo(s == Spread.SETTINGS ? lastBack : lastSpread.back() ? Spread.SELF : lastSpread, null);
            return;
        }
        if (s == Spread.TREE) {   // the record of progression is the advancement tree; back here when it closes
            if (minecraft != null && minecraft.player != null) {
                minecraft.setScreen(new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this));
            }
            return;
        }
        if (s == spread && skill == open) return;
        if (s.back() != spread.back()) {
            if (spread.back()) lastBack = spread;
            else lastSpread = spread;
        }
        settings.turned();
        spread = s;
        open = skill;
        focus = skill != null ? skill : focus;
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    // ---- Self ------------------------------------------------------------------------------------------------

    private void self(GuiGraphics g) {
        LedgerView.Self c = view.character();
        int x = lp(), y = pageTop();
        header(g, minecraft.player.getName().copy(), x, y);
        y += 20;
        text(g, tr("character_level", c.level()), x, y, INK);
        y += 11;
        boolean capped = c.to() <= c.from();
        float f = capped ? 1f : (float) ((c.xp() - c.from()) / (c.to() - c.from()));
        bar(g, x, y, PAGE_W - 6, 5, f, RESONANT);
        hot(x, y - 2, PAGE_W - 6, 8, null, List.of(capped ? tr("character_max")
                        : tr("character_xp", num(c.xp() - c.from()), num(c.to() - c.from()), c.level() + 1),
                tr("character_how").copy().withStyle(ChatFormatting.GRAY)));
        y += 10;
        text(g, c.drafts() > 0 ? tr("drafts_waiting", c.drafts()) : tr("drafts_none"), x, y, c.drafts() > 0 ? GOLD : INK);
        hot(x, y - 1, PAGE_W - 6, 10, () -> turnTo(Spread.DRAFT, null), List.of(tr("to_draft")));
        y += 14;

        if (c.background() != null) {
            text(g, tr("background", c.background()), x, y, INK);
            y += 10;
            y = wrap(g, tr("trait", c.trait()), x, y, PAGE_W - 6, 0xFF3E6A2A);
            MutableComponent flaw = tr("flaw", c.flaw()).copy();
            if (c.flawOff()) flaw.withStyle(ChatFormatting.STRIKETHROUGH);
            y = wrap(g, flaw, x, y, PAGE_W - 6, c.flawOff() ? FADED : RED_INK);
            if (c.canBuyFlaw()) {
                y += 2;
                Component buy = tr("buy_flaw");
                text(g, buy, x, y, GOLD);
                hot(x, y - 1, font.width(buy), 10, () -> send(Ledger.Action.FLAW, ""), List.of(tr("buy_flaw_tip")));
            }
        } else {
            text(g, tr("choose_background"), x, y, GOLD);
            y += 11;
            for (LedgerView.BackgroundLine b : view.backgrounds()) {
                if (y > pageBottom() - 10) break;
                text(g, "• " + b.name(), x, y, INK);
                String[] head = b.headStart().split(",");
                hot(x, y - 1, PAGE_W - 6, 10, () -> send(Ledger.Action.BACKGROUND, b.id()), List.of(
                        lit(b.name()).withStyle(ChatFormatting.GOLD),
                        tr("head_start", skillName(head[0]), head.length > 1 ? skillName(head[1]) : ""),
                        tr("trait", b.trait()).copy().withStyle(ChatFormatting.GREEN),
                        tr("flaw", b.flaw()).copy().withStyle(ChatFormatting.RED),
                        tr("choose_once").copy().withStyle(ChatFormatting.GRAY)));
                y += 10;
            }
        }

        // Right page: the attribute picks.
        x = rp();
        y = pageTop();
        header(g, tr("attributes"), x, y);
        y += 20;
        for (Attribute a : Attribute.values()) {
            int n = c.attributes()[a.ordinal()];
            Component name = Component.translatable("exile_core.attribute." + a.id());
            text(g, name, x, y, INK);
            right(g, Integer.toString(n), x + PAGE_W - 8, y, INK);
            hot(x, y - 1, PAGE_W - 6, 11, null, List.of(name.copy().withStyle(ChatFormatting.GOLD), tr("attribute." + a.id())));
            y += 12;
        }
        y += 4;
        y = wrap(g, tr("altogether_line", c.limbBonus(), c.stamina(), c.carry(), c.mana()), x, y, PAGE_W - 6, FADED);
        int foot = Math.max(y + 4 + RES_H, pageBottom() - 18);
        resonance(g, x, foot - RES_H);
        purse(g, x, foot);
    }

    private static final int RES_H = 16;
    private int resSeen = -1, resDelta;
    private long resUntil;

    /**
     * The body's Resonance (#284), held over capacity in Resonant blue above the purse, read from {@link ResonancePool}
     * (the client's synced bar). A change while the book is open is pencilled beside it for a few seconds and fades,
     * the way the HUD's gain ticker does. Nothing is drawn when no mod holds a bar.
     */
    private void resonance(GuiGraphics g, int x, int y) {
        int have = ResonancePool.amount(minecraft.player), cap = ResonancePool.capacity(minecraft.player);
        if (cap <= 0) return;
        long now = System.currentTimeMillis();
        if (resSeen >= 0 && have != resSeen) {
            resDelta = (now < resUntil ? resDelta : 0) + have - resSeen;
            resUntil = now + 3000;
        }
        resSeen = have;
        text(g, tr("resonance"), x, y, RESONANT);
        right(g, have + " / " + cap, x + PAGE_W - 8, y, RESONANT);
        bar(g, x, y + 10, PAGE_W - 6, 3, have / (float) cap, RESONANT);
        if (now < resUntil && resDelta != 0) {
            int alpha = (int) Mth.clamp((resUntil - now) / 3000f * 255, 40, 255);
            String note = (resDelta > 0 ? "+" : "") + resDelta;
            int w = font.width(tr("resonance"));
            g.drawString(font, note, x + w + 4, y, (alpha << 24) | (resDelta > 0 ? RESONANT : RED_INK) & 0xFFFFFF, false);
        }
        hot(x, y - 1, PAGE_W - 6, RES_H - 2, null, List.of(tr("resonance_tip").copy().withStyle(ChatFormatting.GRAY)));
    }

    /** The coin purse along the foot of the Self page, in the purse strip's leather, platinum first (#217). */
    private void purse(GuiGraphics g, int x, int y) {
        int w = PAGE_W - 6, cell = (w - 4) / 4;
        long[] counts = PurseClient.counts();
        g.fill(x, y, x + w, y + 18, PurseClient.LEATHER_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + 17, PurseClient.LEATHER);
        for (int i = 0; i < 4; i++) {
            int kind = 3 - i, cx = x + 2 + i * cell;
            ItemStack coin = Purse.coin(Purse.Kind.values()[kind], 1);
            if (coin.isEmpty()) continue;
            boolean none = counts[kind] == 0;
            g.renderItem(coin, cx, y + 1);
            if (none) g.fill(cx, y + 1, cx + 16, y + 17, 0x88402A18);
            String n = counts[kind] > 999 ? "999+" : Long.toString(counts[kind]);
            g.drawString(font, n, cx + cell - 2 - font.width(n), y + 9, none ? 0xFF8A7560 : 0xFFFFF0D0, true);
        }
        hot(x, y, w, 18, null, List.of(Component.translatable("exile_core.purse.title", PurseClient.format(Purse.ClientState.copper()))));
    }

    private static Component skillName(String id) { return com.cybersicilian.exile_core.skills.SkillTable.name(id); }

    // ---- Meals and home --------------------------------------------------------------------------------------

    static final int[] NUTRIENT_COLOURS = {0xFFC8862A, 0xFFA83A2A, 0xFFD8B43A, 0xFF5A8A2A};
    static final String[] NUTRIENTS = {"carbs", "protein", "fat", "vitamins"};

    private void meals(GuiGraphics g) {
        LedgerView.Meals m = view.meals();
        int x = lp(), y = pageTop();
        header(g, tr("calories"), x, y);
        y += 20;
        text(g, tr("calories_line", num(m.calories()), num(m.max())), x, y, INK);
        y += 10;
        float f = m.max() <= 0 ? 0 : (float) (m.calories() / m.max());
        bar(g, x, y, PAGE_W - 6, 6, f, f < 0.10f ? 0xFFB03A2E : f < 0.25f ? 0xFFD08A2E : 0xFFD9B44A);
        y += 10;
        if (m.calories() <= 0) y = wrap(g, tr("no_calories"), x, y, PAGE_W - 6, RED_INK) + 2;
        y += 4;
        text(g, tr("nutrients"), x, y, INK);
        y += 11;
        for (int i = 0; i < 4; i++) {
            text(g, tr("nutrient." + NUTRIENTS[i]), x, y, INK);
            bar(g, x + 50, y + 1, PAGE_W - 82, 6, (float) (m.nutrients()[i] / 40.0), NUTRIENT_COLOURS[i]);
            right(g, String.format(Locale.ROOT, "%.0f", m.nutrients()[i]), x + PAGE_W - 6, y, FADED);
            y += 11;
        }
        y += 4;
        factor(g, x, y, "density", m.density(), false);
        factor(g, x, y + 10, "balance", m.balance(), true);
        factor(g, x, y + 20, "variety", m.variety(), true);
        y += 34;
        // a good table's effects still on you (the only place they are spelled out)
        for (LedgerView.TableLine t : view.table()) {
            if (y > pageBottom() - 10) break;
            text(g, Component.translatable("exile_core.table_effect." + t.effect()), x, y, GOLD);
            right(g, t.minutes() + " min", x + PAGE_W - 6, y, FADED);
            y += 10;
        }

        // Right page: the reckoning, set out as a sum, and the meals behind it.
        x = rp();
        y = pageTop();
        header(g, tr("reckoning"), x, y);
        y += 20;
        text(g, tr(m.needsOff() ? "meals_lich" : "meals"), x, y, INK);
        right(g, mult(m.meals()), x + PAGE_W - 8, y, INK);
        hot(x, y - 1, PAGE_W - 6, 10, null, List.of(tr(m.needsOff() ? "meals_lich_tip" : "meals_tip")));
        y += 10;
        text(g, tr("home", String.format(Locale.ROOT, "%.1f", m.homeScore())), x, y, INK);
        right(g, mult(m.home()), x + PAGE_W - 8, y, INK);
        hot(x, y - 1, PAGE_W - 6, 10, null, List.of(tr("home_tip")));
        y += 11;
        g.fill(x, y, x + PAGE_W - 6, y + 1, INK);
        y += 4;
        text(g, tr("all_xp"), x, y, RESONANT);
        right(g, mult(m.total()), x + PAGE_W - 8, y, RESONANT);
        y += 16;
        text(g, tr("recent_meals"), x, y, INK);
        y += 11;
        if (m.recent().isEmpty()) {
            wrap(g, tr("no_meals"), x, y, PAGE_W - 6, FADED);
            return;
        }
        for (LedgerView.MealLine meal : m.recent()) {
            if (y > pageBottom() - 16) break;
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(meal.food()));
            ItemStack stack = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
            if (!stack.isEmpty()) g.renderItem(stack, x, y - 3);
            String name = stack.isEmpty() ? meal.food() : stack.getHoverName().getString();
            g.drawString(font, font.plainSubstrByWidth(name, PAGE_W - 66), x + 19, y + 1, INK, false);
            right(g, num(meal.calories()) + " Cal", x + PAGE_W - 8, y + 1, FADED);
            hot(x, y - 3, PAGE_W - 6, 16, null, List.of(lit(name), tr("tier." + meal.tier())));
            y += 17;
        }
    }

    private void factor(GuiGraphics g, int x, int y, String key, double v, boolean isMult) {
        text(g, tr(key), x, y, INK);
        right(g, isMult ? mult(v) : String.format(Locale.ROOT, "%.0f%%", v * 100), x + PAGE_W - 6, y, FADED);
        hot(x, y - 1, PAGE_W - 6, 10, null, List.of(tr(key + "_tip")));
    }

    // ---- Input -----------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double screenX, double screenY, int button) {
        double mouseX = screenX / k, mouseY = screenY / k;
        if (spread.back() && settings.mouseClicked(spread, mouseX, mouseY, button)) return true;
        if (button == 1 && open != null) {   // right-click closes the stars, back to the area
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
        if (spread.back() && settings.scrolled(spread, mouseX / k, mouseY / k, scrollY)) return true;
        turn(scrollY < 0 ? 1 : -1);
        return true;
    }

    /** Turns a spread forward or back through the ribbons showing, passing over the Tree (a screen of its own). */
    private void turn(int dir) {
        int n = Spread.values().length;
        Spread next = spread;
        for (int i = 0; i < n; i++) {
            next = Spread.values()[Math.floorMod(next.ordinal() + dir, n)];
            if (!next.jump() && shown(next)) break;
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
        return settings.charTyped(spread, ch) || super.charTyped(ch, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (settings.keyPressed(spread, keyCode, scanCode)) return true;
        if (LedgerClient.OPEN.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) { turn(1); return true; }
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) { turn(-1); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
