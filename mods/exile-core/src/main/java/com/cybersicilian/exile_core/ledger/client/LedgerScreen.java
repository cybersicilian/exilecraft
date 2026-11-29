package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.body.BodyClientState;
import com.cybersicilian.exile_core.body.BodySync;
import com.cybersicilian.exile_core.body.client.BodyClient;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.purse.client.PurseClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger, held open in front of you (#51; Design tab: the Ledger holds every progression surface). A leather
 * book with parchment pages and cloth ribbons, drawn over the world (no dimming, the game keeps running). Ribbons
 * or the scroll wheel turn the spreads: the character, feats, the three skill areas (click a skill for its
 * constellation of stars), meals and home, the body, the Leads (what you mean to do next), the Places found and Notes. Every number you plan with sits on one of these pages.
 *
 * <p>Drawn with fills in the UI kit's colours until the art thread's sprites land; each surface checks for its
 * sprite first ({@code textures/gui/sprites/ledger/*.png}: cover, page_left, page_right, ribbon, star_taken,
 * star_open, star_locked).
 */
public final class LedgerScreen extends Screen {
    // The UI kit: leather, brass, parchment, ink, and Resonance blue for what grows.
    static final int LEATHER = 0xFF4A2E1C, LEATHER_HI = 0xFF6B4A2E, BRASS = 0xFFB8913E, BRASS_DARK = 0xFF7A5A22;
    public static final int PAPER = 0xFFEADCB8, PAPER_SHADE = 0xFFD9C79E, PAPER_EDGE = 0xFFC8B488;
    public static final int INK = 0xFF3A2A1A, FADED = 0xFF8C785A, RED_INK = 0xFF8A2A1A, GOLD = 0xFFA8781A, RESONANT = 0xFF3F7FB8;
    static final int BW = 320, BH = 200;
    public static final int PAGE_W = 142;

    enum Spread {
        SELF(0xFF8A2A22), FEATS(0xFF5A3A7A), SETTLE(0xFF3E6A2A), MAKE(0xFF9A6A2A), FIGHT(0xFF6A2A3A),
        MEALS(0xFFB07A2A), HOME(0xFF7A4A2A), BODY(0xFF2A4A6A), LEADS(0xFF3A5A52), PLACES(0xFF4A5A3A), NOTES(0xFF5A4A3A),
        FISHING(0xFF2A5A7A), BESTIARY(0xFF2A6A5A);

        final int cloth;

        Spread(int cloth) { this.cloth = cloth; }

        Skill.Area area() {
            return switch (this) {
                case SETTLE -> Skill.Area.SETTLE;
                case MAKE -> Skill.Area.MAKE;
                case FIGHT -> Skill.Area.FIGHT;
                default -> null;
            };
        }

        static Spread of(Skill.Area a) {
            return switch (a) {
                case SETTLE -> SETTLE;
                case MAKE -> MAKE;
                case FIGHT -> FIGHT;
            };
        }
    }

    private record Hotspot(int x, int y, int w, int h, Runnable click, List<Component> tip) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    static Spread lastSpread = Spread.SELF;

    private LedgerView view;
    private Spread spread = lastSpread;
    /** The skill whose stars are open, or null for the area's list. */
    private Skill open;
    /** The skill shown on an area's right page (hovered, or the last one hovered). */
    private Skill focus;
    private final BestiaryPage bestiaryPage = new BestiaryPage();
    private int left, top;
    private final List<Hotspot> hotspots = new ArrayList<>();

    LedgerScreen(LedgerView view) {
        super(Component.translatable("exile_core.ledger.title"));
        this.view = view;
        LedgerSketches.clear();
    }

    void update(LedgerView v) { this.view = v; }

    @Override
    protected void init() {
        left = (width - BW) / 2;
        top = Math.max(18, height - BH - 10);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /** The world stays in view: the book is held, not a menu over a dimmed game. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, height / 2, width, height, 0x00000000, 0x60000000);
    }

    @Override
    public void onClose() {
        lastSpread = spread;
        super.onClose();
    }

    // ---- Drawing helpers -------------------------------------------------------------------------------------

    private static boolean has(ResourceLocation id) {
        return net.minecraft.client.Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name()
                .equals(MissingTextureAtlasSprite.getLocation()) == false;
    }

    static ResourceLocation sprite(String name) { return ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/" + name); }

    private int lp() { return left + 12; }

    private int rp() { return left + BW / 2 + 6; }

    private int pageTop() { return top + 10; }

    private int pageBottom() { return top + BH - 14; }

    private void text(GuiGraphics g, Component c, int x, int y, int colour) { g.drawString(font, c, x, y, colour, false); }

    private void text(GuiGraphics g, String s, int x, int y, int colour) { g.drawString(font, s, x, y, colour, false); }

    private void right(GuiGraphics g, String s, int xRight, int y, int colour) { g.drawString(font, s, xRight - font.width(s), y, colour, false); }

    private int wrap(GuiGraphics g, Component c, int x, int y, int w, int colour) {
        for (FormattedCharSequence line : font.split(c, w)) {
            g.drawString(font, line, x, y, colour, false);
            y += font.lineHeight;
        }
        return y;
    }

    private int lines(Component c, int w) { return font.split(c, w).size(); }

    private void header(GuiGraphics g, Component c, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, c, 0, 0, INK, false);
        g.pose().popPose();
        g.fill(x, y + 13, x + PAGE_W - 6, y + 14, PAPER_EDGE);
    }

    private void bar(GuiGraphics g, int x, int y, int w, int h, float f, int colour) {
        g.fill(x, y, x + w, y + h, PAPER_EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PAPER_SHADE);
        int fill = Math.round((w - 2) * Math.max(0, Math.min(1, f)));
        if (fill > 0) g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, colour);
    }

    private void hot(int x, int y, int w, int h, Runnable click, List<Component> tip) { hotspots.add(new Hotspot(x, y, w, h, click, tip)); }

    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    private static MutableComponent lit(String s) { return Component.literal(s); }

    private static String num(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

    private static String mult(double v) { return String.format(Locale.ROOT, "×%.2f", v); }

    private void send(Ledger.Action a, String arg) { PacketDistributor.sendToServer(new Ledger.Act(a, arg)); }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + Math.round((x1 - x0) * (i / (float) Math.max(1, steps)));
            int y = y0 + Math.round((y1 - y0) * (i / (float) Math.max(1, steps)));
            g.fill(x, y, x + 1, y + 1, colour);
        }
    }

    // ---- The book --------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        hotspots.clear();
        ribbons(g, mouseX, mouseY);
        cover(g);
        if (view == null) {
            g.drawCenteredString(font, tr("opening"), left + BW / 2, top + BH / 2, FADED);
            return;
        }
        switch (spread) {
            case SELF -> self(g);
            case FEATS -> feats(g);
            case SETTLE, MAKE, FIGHT -> {
                if (open != null && open.area() == spread.area()) stars(g, mouseX, mouseY);
                else area(g, mouseX, mouseY, spread.area());
            }
            case MEALS -> meals(g);
            case HOME -> home(g, mouseX, mouseY);
            case BODY -> body(g);
            case LEADS -> leads(g);
            case PLACES -> places(g);
            case NOTES -> notes(g);
            case FISHING -> fishing(g);
            case BESTIARY -> bestiaryPage.draw(g, font, view.bestiary(), mouseX, mouseY, lp(), rp(), pageTop(), pageBottom(), this::hot);
        }
        footer(g);
        for (Hotspot h : hotspots) {
            if (h.in(mouseX, mouseY)) {
                if (h.click != null) g.fill(h.x, h.y + h.h - 1, h.x + h.w, h.y + h.h, 0x553A2A1A);
                if (h.tip != null && !h.tip.isEmpty()) g.renderComponentTooltip(font, h.tip, mouseX, mouseY);
                break;
            }
        }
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

    private void ribbons(GuiGraphics g, int mouseX, int mouseY) {
        Spread[] all = Spread.values();
        Component[] labels = new Component[all.length];
        int natural = 0;
        for (int i = 0; i < all.length; i++) {
            labels[i] = tr("tab." + all[i].name().toLowerCase(Locale.ROOT));
            natural += Math.max(26, font.width(labels[i]) + 6);
        }
        // the ribbons always fit the cover: when they would run past it, every ribbon and its label narrow alike
        int room = BW - 16 - 2 * (all.length - 1);
        float k = Math.min(1f, room / (float) natural);
        int x = left + (k < 1f ? 8 : 14);
        for (int i = 0; i < all.length; i++) {
            Spread s = all[i];
            boolean on = s == spread;
            int w = Math.round(Math.max(26, font.width(labels[i]) + 6) * k);
            int y = top - (on ? 14 : 11);
            g.fill(x, y, x + w, top + 2, on ? s.cloth : darker(s.cloth));
            g.fill(x, y, x + w, y + 1, 0x30FFFFFF);
            g.pose().pushPose();
            g.pose().translate(x + w / 2f, y + 3, 0);
            g.pose().scale(k, k, 1f);
            g.drawString(font, labels[i], -font.width(labels[i]) / 2, 0, on ? 0xFFF4E8C8 : 0xFFC8B898, false);
            g.pose().popPose();
            hot(x, y, w, top + 2 - y, () -> turnTo(s, null), null);
            x += w + 2;
        }
    }

    private static int darker(int c) {
        int r = (c >> 16 & 0xFF) * 3 / 4, gr = (c >> 8 & 0xFF) * 3 / 4, b = (c & 0xFF) * 3 / 4;
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    private void footer(GuiGraphics g) {
        int n = spread.ordinal() * 2 + 1;
        String a = "— " + n + " —", b = "— " + (n + 1) + " —";
        g.drawString(font, a, lp() + (PAGE_W - font.width(a)) / 2, pageBottom() + 2, PAPER_EDGE, false);
        g.drawString(font, b, rp() + (PAGE_W - font.width(b)) / 2, pageBottom() + 2, PAPER_EDGE, false);
    }

    void turnTo(Spread s, Skill skill) {
        if (s == spread && skill == open) return;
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
        float f = c.to() <= c.from() ? 1f : (float) ((c.xp() - c.from()) / (c.to() - c.from()));
        bar(g, x, y, PAGE_W - 6, 5, f, RESONANT);
        hot(x, y - 2, PAGE_W - 6, 8, null, List.of(tr("character_xp", num(c.xp() - c.from()), num(c.to() - c.from()), c.level() + 1),
                tr("character_xp_how").copy().withStyle(ChatFormatting.GRAY)));
        y += 9;
        y = wrap(g, tr("character_how"), x, y, PAGE_W - 6, FADED) + 4;
        text(g, tr("perk_points", c.perkFree()), x, y, c.perkFree() > 0 ? GOLD : INK);
        y += 10;
        text(g, tr("attribute_picks", c.picksFree()), x, y, c.picksFree() > 0 ? GOLD : INK);
        y += 10;
        int nextFeat = (c.featsEarned() + 1) * 10;
        text(g, c.featsFree() > 0 ? tr("feats_free", c.featsFree()) : tr("feats_next", nextFeat), x, y, c.featsFree() > 0 ? GOLD : INK);
        hot(x, y - 1, PAGE_W - 6, 10, () -> turnTo(Spread.FEATS, null), List.of(tr("to_feats")));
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
            text(g, Component.translatable("exile_core.attribute." + a.id()), x, y, INK);
            right(g, Integer.toString(n), x + PAGE_W - 24, y, INK);
            if (c.picksFree() > 0) {
                int bx = x + PAGE_W - 18, by = y - 2;
                g.fill(bx, by, bx + 11, by + 11, BRASS_DARK);
                g.fill(bx + 1, by + 1, bx + 10, by + 10, BRASS);
                g.drawString(font, "+", bx + 3, by + 2, 0xFF2A1A0A, false);
                hot(bx, by, 11, 11, () -> send(Ledger.Action.ATTRIBUTE, a.id()), List.of(tr("pick", Component.translatable("exile_core.attribute." + a.id()))));
            }
            y += 10;
            y = wrap(g, tr("attribute." + a.id()), x + 4, y, PAGE_W - 10, FADED) + 5;
        }
        y += 2;
        text(g, tr("altogether"), x, y, INK);
        y += 10;
        y = wrap(g, tr("altogether_line", c.limbBonus(), c.stamina(), c.carry(), c.mana()), x + 4, y, PAGE_W - 10, FADED);
        purse(g, x, Math.max(y + 4, pageBottom() - 18));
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

    private static Component skillName(String id) { return Component.translatable("exile_core.skill." + id.trim()); }

    // ---- Feats -----------------------------------------------------------------------------------------------

    private void feats(GuiGraphics g) {
        LedgerView.Self c = view.character();
        int x = lp(), y = pageTop();
        header(g, tr("feats"), x, y);
        y += 20;
        y = wrap(g, tr("feats_how", c.featsFree()), x, y, PAGE_W - 6, FADED) + 4;
        List<LedgerView.FeatLine> all = view.feats();
        int perPage = (pageBottom() - y) / 11;
        int i = 0;
        for (int page = 0; page < 2; page++) {
            int px = page == 0 ? lp() : rp();
            int py = page == 0 ? y : pageTop() + 4;
            int room = page == 0 ? perPage : (pageBottom() - py) / 11;
            for (int k = 0; k < room && i < all.size(); k++, i++) {
                LedgerView.FeatLine f = all.get(i);
                boolean can = !f.taken() && c.featsFree() > 0;
                String mark = f.taken() ? "★ " : can ? "☆ " : "· ";
                text(g, mark + f.name(), px, py, f.taken() ? GOLD : can ? INK : FADED);
                List<Component> tip = new ArrayList<>();
                tip.add(lit(f.name()).withStyle(ChatFormatting.GOLD));
                tip.add(lit(f.text()));
                tip.add((f.taken() ? tr("taken") : can ? tr("click_take_feat") : tr("feat_wait")).copy().withStyle(ChatFormatting.GRAY));
                hot(px, py - 1, PAGE_W - 6, 11, can ? () -> send(Ledger.Action.FEAT, f.id()) : null, tip);
                py += 11;
            }
        }
    }

    // ---- Skills: an area -------------------------------------------------------------------------------------

    private void area(GuiGraphics g, int mouseX, int mouseY, Skill.Area area) {
        int x = lp(), y = pageTop();
        header(g, tr("area." + area.id()), x, y);
        y += 18;
        y = wrap(g, tr("area." + area.id() + ".blurb"), x, y, PAGE_W - 6, FADED) + 3;
        List<Skill> skills = area.skills();
        if (focus == null || focus.area() != area) focus = skills.get(0);
        int row = Math.min(19, (pageBottom() - y) / skills.size());
        for (Skill s : skills) {
            LedgerView.SkillPage p = view.skill(s);
            if (p == null) continue;
            boolean hover = mouseX >= x - 2 && mouseX < x + PAGE_W - 4 && mouseY >= y - 2 && mouseY < y + row - 2;
            if (hover) {
                focus = s;
                g.fill(x - 2, y - 2, x + PAGE_W - 4, y + row - 2, PAPER_SHADE);
            }
            String name = (p.working() ? "✦ " : "") + Component.translatable("exile_core.skill." + s.id()).getString();
            text(g, name, x, y, INK);
            String lvl = Integer.toString(p.level());
            right(g, lvl, x + PAGE_W - 8, y, INK);
            if (p.legendary() > 0) right(g, "★".repeat(Math.min(3, p.legendary())), x + PAGE_W - 12 - font.width(lvl), y, GOLD);
            bar(g, x, y + 10, PAGE_W - 8, 3, p.fraction(), RESONANT);
            final Skill target = s;
            hot(x - 2, y - 2, PAGE_W - 2, row, () -> turnTo(spread, target), null);
            y += row;
        }

        // Right page: the focused skill.
        LedgerView.SkillPage p = view.skill(focus);
        if (p == null) return;
        x = rp();
        y = pageTop();
        header(g, Component.translatable("exile_core.skill." + focus.id()), x, y);
        y += 20;
        y = skillSummary(g, p, x, y);
        LedgerView.Unlock next = p.unlocks().stream().filter(u -> u.level() > p.level()).findFirst().orElse(null);
        if (next != null) {
            y += 3;
            y = wrap(g, tr("next_unlock", next.level(), next.text()), x, y, PAGE_W - 6, INK);
        }
        y += 3;
        text(g, tr("stars_taken", p.taken(), p.stars().size() - 1), x, y, INK);
        y += 12;
        wrap(g, tr("click_for_stars"), x, Math.max(y, pageBottom() - 18), PAGE_W - 6, FADED);
    }

    /** Level, XP, how it trains, and its flat bonuses now. Returns the next y. */
    private int skillSummary(GuiGraphics g, LedgerView.SkillPage p, int x, int y) {
        text(g, tr("skill_level", p.level(), num(p.xp() - p.from()), num(p.to() - p.from())), x, y, INK);
        y += 10;
        bar(g, x, y, PAGE_W - 6, 4, p.fraction(), RESONANT);
        y += 8;
        if (!p.trainedBy().isEmpty()) y = wrap(g, tr("trained_by", p.trainedBy()), x, y, PAGE_W - 6, FADED);
        if (!p.stations().isEmpty() && !p.stations().equalsIgnoreCase("none")) y = wrap(g, tr("stations", p.stations()), x, y, PAGE_W - 6, FADED);
        for (LedgerView.Bonus b : p.bonuses()) y = wrap(g, lit(b.value() + " " + b.text()), x, y, PAGE_W - 6, 0xFF3E6A2A);
        return y;
    }

    // ---- Skills: one constellation ---------------------------------------------------------------------------

    private void stars(GuiGraphics g, int mouseX, int mouseY) {
        LedgerView.SkillPage p = view.skill(open);
        if (p == null) return;
        int x = lp(), y = pageTop();
        MutableComponent title = Component.translatable("exile_core.skill." + open.id()).copy();
        if (p.legendary() > 0) title.append(" " + "★".repeat(Math.min(3, p.legendary())));
        header(g, title, x, y);
        y += 20;
        y = skillSummary(g, p, x, y) + 3;
        text(g, tr("unlocks"), x, y, INK);
        y += 10;
        for (LedgerView.Unlock u : p.unlocks()) {
            Component line = lit((u.level() <= p.level() ? "✓ " : "   ") + u.level() + "  " + u.text());
            int h = lines(line, PAGE_W - 6) * font.lineHeight;
            if (y + h > pageBottom() - 12) break;
            y = wrap(g, line, x, y, PAGE_W - 6, u.level() <= p.level() ? INK : FADED);
        }
        if (p.canLegendary()) {
            Component leg = tr("make_legendary");
            text(g, leg, x, pageBottom() - 20, GOLD);
            hot(x, pageBottom() - 21, font.width(leg), 10, () -> send(Ledger.Action.LEGENDARY, open.id()), List.of(tr("legendary_tip")));
        }
        Component back = tr("back", tr("area." + open.area().id()));
        text(g, back, x, pageBottom() - 9, FADED);
        hot(x, pageBottom() - 10, font.width(back), 10, () -> turnTo(spread, null), null);

        // Right page: the stars. The root at the foot, three branches rising from it, capstones at the top.
        x = rp();
        y = pageTop();
        header(g, tr("stars"), x, y);
        right(g, tr("points_free", view.character().perkFree()).getString(), x + PAGE_W - 6, y + 3,
                view.character().perkFree() > 0 ? GOLD : FADED);
        LedgerView.Star root = p.stars().stream().filter(s -> s.branch() == null).findFirst().orElse(null);
        int rootX = x + (PAGE_W - 6) / 2, rootY = pageBottom() - 10;
        int[] colX = {x + 22, x + (PAGE_W - 6) / 2, x + PAGE_W - 28};
        int rowGap = (rootY - (pageTop() + 44)) / 5;
        List<String> branches = p.branches();
        for (int b = 0; b < Math.min(3, branches.size()); b++) {
            String branch = branches.get(b);
            List<LedgerView.Star> nodes = p.stars().stream().filter(s -> branch.equals(s.branch())).toList();
            String label = nodes.isEmpty() ? branch : prettyBranch(branch);
            g.drawString(font, font.plainSubstrByWidth(label, 46), colX[b] - Math.min(46, font.width(label)) / 2, pageTop() + 20, FADED, false);
            int px = rootX, py = rootY;
            boolean prevTaken = root != null && root.state() == 2;
            for (int i = 0; i < nodes.size(); i++) {
                LedgerView.Star s = nodes.get(i);
                int sx = colX[b], sy = rootY - 18 - i * rowGap;
                line(g, px, py, sx, sy, prevTaken && s.state() == 2 ? GOLD : PAPER_EDGE);
                px = sx;
                py = sy;
                prevTaken = s.state() == 2;
            }
            for (int i = 0; i < nodes.size(); i++) star(g, nodes.get(i), colX[b], rootY - 18 - i * rowGap, mouseX, mouseY);
        }
        if (root != null) star(g, root, rootX, rootY, mouseX, mouseY);
    }

    private static String prettyBranch(String id) {
        String s = id.replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private void star(GuiGraphics g, LedgerView.Star s, int cx, int cy, int mouseX, int mouseY) {
        int r = s.capstone() ? 5 : s.branch() == null ? 5 : 4;
        String key = s.state() == 2 ? "star_taken" : s.state() == 1 ? "star_open" : "star_locked";
        if (has(sprite(key))) {
            g.blitSprite(sprite(key), cx - r - 1, cy - r - 1, 2 * r + 2, 2 * r + 2);
        } else {
            int edge = s.state() == 2 ? BRASS_DARK : s.state() == 1 ? RESONANT : PAPER_EDGE;
            int fill = s.state() == 2 ? 0xFFE8C060 : s.state() == 1 ? 0xFFCFE4F4 : PAPER_SHADE;
            for (int dy = -r; dy <= r; dy++) {   // a diamond, the pack's star
                int half = r - Math.abs(dy);
                g.fill(cx - half - 1, cy + dy, cx + half + 2, cy + dy + 1, edge);
                if (half > 0) g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, fill);
            }
            if (s.state() == 1 && (System.currentTimeMillis() / 500) % 2 == 0) g.fill(cx, cy, cx + 1, cy + 1, RESONANT);
        }
        if (s.branch() != null) g.drawString(font, Integer.toString(s.level()), cx + r + 2, cy - 3, s.state() == 0 ? PAPER_EDGE : FADED, false);
        List<Component> tip = new ArrayList<>();
        tip.add(lit(s.name()).withStyle(s.capstone() ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
        tip.add(lit(s.text()));
        if (s.state() == 2) tip.add(tr("taken").copy().withStyle(ChatFormatting.GOLD));
        else if (s.state() == 1) tip.add((s.branch() == null ? tr("click_root") : tr("click_take")).copy().withStyle(ChatFormatting.AQUA));
        else tip.add(tr("why." + s.why().toLowerCase(Locale.ROOT), s.level()).copy().withStyle(ChatFormatting.GRAY));
        hot(cx - r - 1, cy - r - 1, 2 * r + 3, 2 * r + 3, s.state() == 1 ? () -> send(Ledger.Action.PERK, s.id()) : null, tip);
    }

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
        text(g, tr("meals"), x, y, INK);
        right(g, mult(m.meals()), x + PAGE_W - 8, y, INK);
        hot(x, y - 1, PAGE_W - 6, 10, null, List.of(tr("meals_tip")));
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

    // ---- Leads -----------------------------------------------------------------------------------------------

    /** The chapter shown on the Leads spread (index into the view's chapters), and the lead open on the right page. */
    static int leadChapter = -1;
    static String leadOpen;

    /**
     * The Leads: what you mean to do, in your own hand, one chapter per act. Left page: the chapter's leads, open
     * ones in ink with the pinned one ribboned, closed ones struck through. Right page: the chosen lead's entry and
     * its steps, each a small sketch with a tick or a tally. Only leads already written in are here.
     */
    private void leads(GuiGraphics g) {
        LedgerClient.leadsRead();
        List<LedgerView.ChapterPage> chapters = view.leads();
        int x = lp(), y = pageTop();
        if (chapters.isEmpty()) {
            header(g, tr("leads"), x, y);
            wrap(g, tr("no_leads"), x, y + 20, PAGE_W - 6, FADED);
            return;
        }
        if (leadChapter < 0 || leadChapter >= chapters.size()) leadChapter = defaultChapter(chapters);
        LedgerView.ChapterPage ch = chapters.get(leadChapter);
        header(g, Component.translatable(ch.title()), x, y);
        if (chapters.size() > 1) {   // turn between chapters with the small arrows beside the heading
            int ax = x + PAGE_W - 22;
            if (leadChapter > 0) {
                text(g, "‹", ax, y + 2, INK);
                hot(ax - 2, y, 8, 10, () -> pickChapter(leadChapter - 1), List.of(Component.translatable(chapters.get(leadChapter - 1).title())));
            }
            if (leadChapter < chapters.size() - 1) {
                text(g, "›", ax + 10, y + 2, INK);
                hot(ax + 8, y, 8, 10, () -> pickChapter(leadChapter + 1), List.of(Component.translatable(chapters.get(leadChapter + 1).title())));
            }
        }
        y += 20;
        LedgerView.LeadPage chosen = null;
        for (LedgerView.LeadPage l : ch.leads()) if (l.id().equals(leadOpen)) chosen = l;
        if (chosen == null) {
            for (LedgerView.LeadPage l : ch.leads()) if (l.id().equals(view.pinned())) chosen = l;
        }
        if (chosen == null) chosen = ch.leads().get(0);
        for (LedgerView.LeadPage l : ch.leads()) {
            if (y > pageBottom() - (ch.closed() ? 30 : 12)) break;
            Component title = Component.translatable(l.title());
            int colour = l.closed() ? FADED : l == chosen ? INK : 0xFF5A4630;
            boolean pinned = l.id().equals(view.pinned());
            if (pinned) {   // a ribbon in the margin
                g.fill(x - 4, y - 1, x - 1, y + 8, RED_INK);
                g.fill(x - 4, y + 8, x - 3, y + 10, RED_INK);
            }
            String s = font.plainSubstrByWidth(title.getString(), PAGE_W - 12);
            text(g, s, x, y, colour);
            if (l.closed()) g.fill(x, y + 4, x + font.width(s), y + 5, 0xA03A2A1A);   // struck through
            else if (l == chosen) g.fill(x, y + 9, x + font.width(s), y + 10, PAPER_EDGE);
            final LedgerView.LeadPage target = l;
            hot(x, y - 1, PAGE_W - 6, 11, () -> {
                leadOpen = target.id();
                if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.4f, 0.4f));
            }, null);
            y += 12;
        }
        if (ch.closed() && ch.closing() != null) {   // the chapter is done: a flourish and a closing line
            int fy = pageBottom() - 26;
            g.fill(x + 20, fy, x + PAGE_W - 26, fy + 1, BRASS_DARK);
            g.fill(x + PAGE_W / 2 - 5, fy - 2, x + PAGE_W / 2 - 1, fy + 3, BRASS);
            wrap(g, Component.translatable(ch.closing()), x, fy + 5, PAGE_W - 6, FADED);
        }
        lead(g, chosen);
    }

    private int defaultChapter(List<LedgerView.ChapterPage> chapters) {
        for (int i = 0; i < chapters.size(); i++) {
            for (LedgerView.LeadPage l : chapters.get(i).leads()) if (l.id().equals(view.pinned())) return i;
        }
        for (int i = chapters.size() - 1; i >= 0; i--) if (!chapters.get(i).closed()) return i;
        return chapters.size() - 1;
    }

    private void pickChapter(int i) {
        leadChapter = i;
        leadOpen = null;
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    /** The right page: one lead's entry, its steps, and the ribbon to pin it. */
    private void lead(GuiGraphics g, LedgerView.LeadPage l) {
        int x = rp(), y = pageTop();
        y = wrap(g, Component.translatable(l.title()), x, y, PAGE_W - 18, l.closed() ? FADED : INK);
        g.fill(x, y + 1, x + PAGE_W - 6, y + 2, PAPER_EDGE);
        if (!l.closed()) {   // the ribbon: pin this lead (or take the ribbon out)
            boolean pinned = l.id().equals(view.pinned());
            int rx = x + PAGE_W - 14, ry = pageTop() - 4;
            g.fill(rx, ry, rx + 6, ry + 12, pinned ? RED_INK : PAPER_EDGE);
            g.fill(rx, ry + 12, rx + 2, ry + 14, pinned ? RED_INK : PAPER_EDGE);
            g.fill(rx + 4, ry + 12, rx + 6, ry + 14, pinned ? RED_INK : PAPER_EDGE);
            hot(rx - 1, ry, 8, 15, () -> send(Ledger.Action.PIN, pinned ? "" : l.id()), List.of(tr(pinned ? "unpin" : "pin")));
        }
        y += 6;
        if (l.body() != null) y = wrap(g, Component.translatable(l.body()), x, y, PAGE_W - 6, FADED) + 4;
        for (LedgerView.StepLine s : l.steps()) {
            if (y > pageBottom() - 16) break;
            ItemStack sketch = sketch(s);
            if (!sketch.isEmpty()) {
                g.renderItem(sketch, x, y - 2);
                if (s.done()) g.fill(x, y - 2, x + 16, y + 14, 0x70EADCB8);   // done: the sketch fades into the page
            } else {
                g.fill(x + 5, y + 3, x + 11, y + 9, s.done() ? FADED : INK);   // a plain ink dot
            }
            Component cap = caption(s, sketch);
            String str = font.plainSubstrByWidth(cap.getString(), PAGE_W - 48);
            text(g, str, x + 19, y + 2, s.done() ? FADED : INK);
            if (s.done()) {
                g.fill(x + 19, y + 6, x + 19 + font.width(str), y + 7, 0x903A2A1A);
                tick(g, x + PAGE_W - 16, y + 1);
            } else if (s.need() > 1) {
                right(g, s.have() + "/" + s.need(), x + PAGE_W - 8, y + 2, FADED);
            }
            hot(x, y - 2, PAGE_W - 6, 16, null, List.of(cap));
            y += 17;
        }
        if (l.closed() && l.closing() != null && y < pageBottom() - 10) {
            wrap(g, Component.translatable(l.closing()), x, y + 2, PAGE_W - 6, RED_INK);
        }
    }

    /** An ink tick. */
    private static void tick(GuiGraphics g, int x, int y) {
        line(g, x, y + 4, x + 2, y + 7, INK);
        line(g, x + 2, y + 7, x + 8, y, INK);
    }

    /** The item drawn beside a step: its sketch, a tag's members in turn, the first item a glob names, an egg. */
    private static ItemStack sketch(LedgerView.StepLine s) {
        String id = s.sketch();
        if (id == null && s.match() != null) {
            String m = s.match().split("\\|")[0].trim();
            if (s.kind().equals("kill")) {
                ResourceLocation rl = ResourceLocation.tryParse(m);
                if (rl != null) id = rl.getNamespace() + ":" + rl.getPath() + "_spawn_egg";
            } else if (!s.kind().equals("biome") && !s.kind().equals("dimension") && !s.kind().equals("advancement")) {
                return LedgerSketches.of(m);
            }
        }
        if (id == null) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item item = rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** The step's caption: its own line if the data gives one, else worded from its kind and subject. */
    private static Component caption(LedgerView.StepLine s, ItemStack sketch) {
        if (s.text() != null) return Component.translatable(s.text(), s.need());
        Component what = sketch.isEmpty() ? Component.literal(s.match() == null ? "" : s.match()) : sketch.getHoverName();
        return switch (s.kind()) {
            case "have" -> tr("step.have", what, s.need());
            case "kill" -> {
                ResourceLocation rl = s.match() == null ? null : ResourceLocation.tryParse(s.match().split("\\|")[0].trim());
                Component name = rl == null ? what : BuiltInRegistries.ENTITY_TYPE.getOptional(rl)
                        .map(t -> (Component) t.getDescription()).orElse(what);
                yield tr("step.kill", name);
            }
            case "skill" -> tr("step.skill", Component.translatable("exile_core.skill." + s.trigger()), s.need());
            case "biome" -> {
                ResourceLocation rl = s.match() == null ? null : ResourceLocation.tryParse(s.match().split("\\|")[0].trim());
                yield tr("step.biome", rl == null ? what : Component.translatable("biome." + rl.getNamespace() + "." + rl.getPath()));
            }
            case "dimension" -> tr("step.dimension", what);
            case "trigger" -> {
                String t = s.trigger() == null ? "" : s.trigger();
                String key = switch (t) {
                    case "pickup", "place", "craft", "eat", "stockpile", "night", "hungry", "respawn" -> "step." + t;
                    default -> "step.trigger." + t.replace(':', '.');
                };
                yield tr(key, what, s.need());
            }
            default -> tr("step.other", what);
        };
    }

    // ---- Places ----------------------------------------------------------------------------------------------

    static final String[] COMPASS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    /**
     * The landmarks walked into (#348), newest first, left page then right: each place's name, then its kind, the
     * day it was found and which way it lies from here. The coordinates are in its tooltip.
     */
    private void places(GuiGraphics g) {
        LedgerClient.placesRead();
        int x = lp(), y = pageTop();
        header(g, tr("places"), x, y);
        y += 20;
        if (view.places().isEmpty()) {
            wrap(g, tr("no_places"), x, y, PAGE_W - 6, FADED);
            return;
        }
        boolean right = false;
        int shown = 0;
        for (LedgerPlaces.Place p : view.places()) {
            if (y + 20 > pageBottom()) {
                if (right) break;
                right = true;
                x = rp();
                y = pageTop() + 4;
            }
            Component kind = placeKind(p.kind());
            text(g, font.plainSubstrByWidth(p.name(), PAGE_W - 6), x, y, shown == 0 ? INK : 0xFF4A3A28);
            String where = where(p).getString();
            text(g, font.plainSubstrByWidth(tr("place_line", kind, p.day() + 1, where).getString(), PAGE_W - 10), x + 4, y + 10, FADED);
            hot(x, y - 1, PAGE_W - 6, 20, null, List.of(lit(p.name()), kind.copy().withStyle(ChatFormatting.GRAY),
                    tr("place_at", p.x(), p.y(), p.z()).copy().withStyle(ChatFormatting.GRAY)));
            y += 22;
            shown++;
        }
        if (shown < view.places().size()) right(g, tr("places_more", view.places().size() - shown).getString(), rp() + PAGE_W - 6, pageBottom() - 8, FADED);
    }

    /** A landmark kind ({@code observatory}) or another mod's structure id, named by the lang file or its path. */
    static Component placeKind(String kind) {
        String path = kind.substring(kind.indexOf(':') + 1);
        String plain = path.isEmpty() ? "" : Character.toUpperCase(path.charAt(0)) + path.substring(1).replace('_', ' ');
        return Component.translatableWithFallback("exile_core.ledger.place_kind." + path, plain);
    }

    /** Which way and how far a place lies from the reader, or "here"; places are in the overworld. */
    private Component where(LedgerPlaces.Place p) {
        var player = minecraft.player;
        if (player == null || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return tr("place_far");
        double dx = p.x() - player.getX(), dz = p.z() - player.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d < 32) return tr("place_here");
        int octant = Math.floorMod(Math.round((float) (Math.toDegrees(Math.atan2(dx, -dz)) / 45.0)), 8);
        return tr("place_way", num(Math.round(d / 10.0) * 10.0), tr("dir." + COMPASS[octant]));
    }

    // ---- Notes -----------------------------------------------------------------------------------------------

    /**
     * The first-steps hints, written down instead of shown on screen: newest first, left page then right. When a
     * note arrives the HUD shows only a small quill for a moment, and the bookmark glows until this page is read.
     */
    private void notes(GuiGraphics g) {
        LedgerClient.notesRead();
        int x = lp(), y = pageTop();
        header(g, tr("notes"), x, y);
        y += 20;
        if (view.notes().isEmpty()) {
            wrap(g, tr("no_notes"), x, y, PAGE_W - 6, FADED);
            return;
        }
        boolean right = false;
        boolean first = true;
        for (String key : view.notes()) {
            Component line = Component.literal("· ").append(Component.translatable(key));
            int h = font.split(line, PAGE_W - 6).size() * font.lineHeight;
            if (y + h > pageBottom()) {
                if (right) break;
                right = true;
                x = rp();
                y = pageTop() + 4;
            }
            y = wrap(g, line, x, y, PAGE_W - 6, first ? INK : FADED) + 3;
            first = false;
        }
    }

    // ---- Fishing (#350): catches on the left, waters on the right; Tide's journal stays out of play -----------

    private void fishing(GuiGraphics g) {
        com.cybersicilian.exile_core.ledger.FishingPage page = com.cybersicilian.exile_core.ledger.FishingPage.latest;
        int x = lp(), y = pageTop();
        header(g, tr("fishing.caught", page.caught().size()), x, y);
        y += 20;
        if (page.caught().isEmpty()) wrap(g, tr("fishing.none"), x, y, PAGE_W - 6, FADED);
        boolean right = false;
        for (com.cybersicilian.exile_core.ledger.FishingPage.Caught c : page.caught()) {
            if (y + 10 > pageBottom()) {
                if (right) break;
                right = true;
                x = rp();
                y = pageTop() + 4;
            }
            Component name = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(c.item())).getDescription();
            Component water = tr("fishing.water." + c.water());
            text(g, Component.literal("· ").append(name), x, y, INK);
            List<Component> tip = new ArrayList<>(List.of(name, water.copy().withStyle(ChatFormatting.GRAY)));
            if (!c.hours().isEmpty()) tip.add(tr("fishing.hours", c.hours()));
            if (!c.weather().isEmpty()) tip.add(tr("fishing.weather", c.weather().replace(",", ", ")));
            if (!c.moon().isEmpty()) tip.add(tr("fishing.moon", c.moon().replace(",", ", ")));
            hot(x, y - 1, PAGE_W - 6, 10, null, tip);
            y += 10;
        }
        if (right) return;
        x = rp();
        y = pageTop();
        header(g, tr("fishing.waters"), x, y);
        y += 20;
        for (com.cybersicilian.exile_core.ledger.FishingPage.WaterLine w : page.waters()) {
            text(g, tr("fishing.water." + w.water()), x, y, w.open() ? INK : FADED);
            right(g, w.open() ? tr("fishing.open").getString() : w.perk().isEmpty() ? tr("fishing.at", w.level()).getString()
                    : tr("fishing.at_node", w.level()).getString(), x + PAGE_W - 6, y, w.open() ? RESONANT : FADED);
            y += 11;
        }
        if (page.reader()) wrap(g, tr("fishing.reader"), x, y + 6, PAGE_W - 6, FADED);
    }

    private void factor(GuiGraphics g, int x, int y, String key, double v, boolean isMult) {
        text(g, tr(key), x, y, INK);
        right(g, isMult ? mult(v) : String.format(Locale.ROOT, "%.0f%%", v * 100), x + PAGE_W - 6, y, FADED);
        hot(x, y - 1, PAGE_W - 6, 10, null, List.of(tr(key + "_tip")));
    }

    // ---- Home ------------------------------------------------------------------------------------------------

    /** Ink washes per room kind, muted to sit on parchment. */
    static final java.util.Map<String, Integer> WASH = java.util.Map.ofEntries(
            java.util.Map.entry("bedroom", 0xFFCBB7CB), java.util.Map.entry("kitchen", 0xFFE2B98E),
            java.util.Map.entry("tavern", 0xFFD9A676), java.util.Map.entry("workshop", 0xFFB7B9BB),
            java.util.Map.entry("farmhouse", 0xFFBFCF92), java.util.Map.entry("storehouse", 0xFFCDB58E),
            java.util.Map.entry("shop", 0xFFE2CF82), java.util.Map.entry("study", 0xFFA6BBCF),
            java.util.Map.entry("shrine", 0xFFBFCDE2), java.util.Map.entry("clinic", 0xFFCFE2D3),
            java.util.Map.entry("guardhouse", 0xFFC79A96), java.util.Map.entry("town_hall", 0xFFDBC596),
            java.util.Map.entry("grave", 0xFFADADA5), java.util.Map.entry("tomb", 0xFFA3A39B));

    /** What each lack looks like on the plan: a small sketch of the thing, struck through in red ink. */
    static final java.util.Map<String, Item> LACK = java.util.Map.of(
            "no_light", Items.TORCH, "no_door", Items.OAK_DOOR, "too_low", Items.LADDER,
            "too_small", Items.OAK_PLANKS, "too_big", Items.STONE_BRICKS, "not_enclosed", Items.GLASS_PANE);

    private static int pack(int x, int z) { return (x << 16) | (z & 0xffff); }

    private static Component roomName(String type) {
        return Component.translatableWithFallback("exile_core.room." + type,
                type.isEmpty() ? "?" : Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' '));
    }

    private void sketch(GuiGraphics g, Item item, int x, int y, boolean struck) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.renderItem(new ItemStack(item), 0, 0);
        g.pose().popPose();
        if (struck) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);   // over the item
            line(g, x, y + 7, x + 7, y, RED_INK);
            g.pose().popPose();
        }
    }

    private void home(GuiGraphics g, int mouseX, int mouseY) {
        LedgerView.Home h = view.home();
        int rowTop = pageTop() + 20, rowH = 11;
        int hover = -1;
        if (mouseX >= rp() && mouseX < rp() + PAGE_W - 6 && mouseY >= rowTop) {
            int i = (mouseY - rowTop) / rowH;
            if (i >= 0 && i < h.rooms().size()) hover = i;
        }

        // Left page: the plan, drawn top-down like a surveyor's sketch.
        int x = lp(), y = pageTop();
        header(g, tr("home_title"), x, y);
        y += 20;
        int areaW = PAGE_W - 6, areaH = pageBottom() - y - 6;
        if (!h.found() || h.width() <= 0 || h.depth() <= 0) {
            // An empty plot: a dashed outline, a bed and a door sketched in, and one line in the margin.
            int bx = x + 24, by = y + 18, bw = areaW - 48, bh = 70;
            for (int i = 0; i < bw; i += 4) { g.fill(bx + i, by, bx + i + 2, by + 1, FADED); g.fill(bx + i, by + bh, bx + i + 2, by + bh + 1, FADED); }
            for (int i = 0; i < bh; i += 4) { g.fill(bx, by + i, bx + 1, by + i + 2, FADED); g.fill(bx + bw, by + i, bx + bw + 1, by + i + 2, FADED); }
            g.renderItem(new ItemStack(Items.RED_BED), bx + 8, by + 8);
            g.renderItem(new ItemStack(Items.OAK_DOOR), bx + bw / 2 - 8, by + bh - 8);
            if (h.present()) sketch(g, Items.GLASS_PANE, bx + bw - 14, by + 6, true);
            wrap(g, tr(h.present() ? "home_draughty" : "home_none"), x, by + bh + 10, areaW, FADED);
        } else {
            int cell = Math.max(1, Math.min(8, Math.min(areaW / h.width(), areaH / h.depth())));
            int ox = x + (areaW - cell * h.width()) / 2, oy = y + (areaH - cell * h.depth()) / 2;
            java.util.Map<Integer, Integer> owner = new java.util.HashMap<>();
            for (int i = 0; i < h.rooms().size(); i++) for (int c : h.rooms().get(i).plan()) owner.putIfAbsent(c, i);
            if (mouseX >= ox && mouseY >= oy) {
                Integer o = owner.get(pack((mouseX - ox) / cell, (mouseY - oy) / cell));
                if (o != null && mouseX < ox + cell * h.width() && mouseY < oy + cell * h.depth()) hover = o;
            }
            for (java.util.Map.Entry<Integer, Integer> e : owner.entrySet()) {
                int cx = e.getKey() >> 16, cz = (short) (int) e.getKey();
                LedgerView.HomeRoom r = h.rooms().get(e.getValue());
                int wash = WASH.getOrDefault(r.type(), PAPER_SHADE);
                if (e.getValue() == hover) wash = darker(wash);
                int px = ox + cx * cell, py = oy + cz * cell;
                g.fill(px, py, px + cell, py + cell, wash);
                int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : sides) {
                    Integer n = owner.get(pack(cx + d[0], cz + d[1]));
                    if (n != null && n.equals(e.getValue())) continue;
                    int colour = n == null ? INK : FADED;
                    if (d[0] == 1) g.fill(px + cell - 1, py, px + cell, py + cell, colour);
                    if (d[0] == -1) g.fill(px, py, px + 1, py + cell, colour);
                    if (d[1] == 1) g.fill(px, py + cell - 1, px + cell, py + cell, colour);
                    if (d[1] == -1) g.fill(px, py, px + cell, py + 1, colour);
                }
            }
            for (int c : h.frontDoors()) {   // front doors: a brass gap in the outer wall
                int px = ox + (c >> 16) * cell, py = oy + ((short) c) * cell;
                g.fill(px, py, px + cell, py + cell, BRASS);
            }
            if (h.bed() >= 0) {
                int px = ox + (h.bed() >> 16) * cell, py = oy + ((short) h.bed()) * cell;
                g.fill(px, py, px + cell, py + cell, 0xFFA83030);
                g.fill(px, py, px + cell, py + Math.max(1, cell / 3), 0xFFF0E8D8);   // the pillow
            }
            // What each room lacks, sketched at its middle.
            for (int i = 0; i < h.rooms().size(); i++) {
                LedgerView.HomeRoom r = h.rooms().get(i);
                if (r.problems().isEmpty() || r.plan().length == 0) continue;
                long sx = 0, sz = 0;
                for (int c : r.plan()) { sx += c >> 16; sz += (short) c; }
                int mx = ox + (int) (sx * cell / r.plan().length), mz = oy + (int) (sz * cell / r.plan().length);
                int gx = mx - 4 * r.problems().size();
                for (String p : r.problems()) {
                    Item item = LACK.get(p);
                    if (item != null) sketch(g, item, gx, mz - 4, true);
                    gx += 9;
                }
            }
            if (hover >= 0) hot(mouseX, mouseY, 1, 1, null, roomTip(h.rooms().get(hover), hover));
        }

        // Right page: the rooms, each with its hearth marks, and the reckoning.
        x = rp();
        y = pageTop();
        header(g, tr("rooms_title"), x, y);
        y = rowTop;
        for (int i = 0; i < h.rooms().size() && y < pageBottom() - 30; i++) {
            LedgerView.HomeRoom r = h.rooms().get(i);
            boolean pending = r.source().equals("pending");
            int nx = x;
            if (r.source().equals("judge")) {   // named by the judge: a small blue seal
                g.fill(x, y + 2, x + 4, y + 6, RESONANT);
                nx += 6;
            }
            MutableComponent name = roomName(r.type()).copy();
            if (pending) name = name.append("…").withStyle(ChatFormatting.ITALIC);
            g.drawString(font, font.substrByWidth(name, PAGE_W - 50 - (nx - x)).getString(), nx, y,
                    i == hover ? RED_INK : pending ? FADED : INK, false);
            if (r.bed()) g.fill(x + PAGE_W - 46, y + 2, x + PAGE_W - 42, y + 6, 0xFFA83030);
            for (int k = 0; k < 5; k++) {   // hearth marks, 0 to 5
                int px = x + PAGE_W - 38 + k * 6;
                g.fill(px, y + 1, px + 5, y + 6, k < r.tier() ? GOLD : PAPER_EDGE);
                if (k < r.tier()) g.fill(px + 1, y + 1, px + 4, y + 2, 0xFFE8C860);
            }
            if (!r.problems().isEmpty()) g.fill(x + PAGE_W - 52, y + 3, x + PAGE_W - 50, y + 5, RED_INK);
            final int index = i;
            hot(x, y - 1, PAGE_W - 6, rowH, pending ? null : () -> {
                send(Ledger.Action.CONTEST_ROOM, Integer.toString(index));
                if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 1f));
            }, roomTip(r, i));
            y += rowH;
        }
        y = pageBottom() - 24;
        g.fill(x, y, x + PAGE_W - 6, y + 1, INK);
        y += 4;
        text(g, tr("home", String.format(Locale.ROOT, "%.1f", h.score())), x, y, INK);
        right(g, mult(h.multiplier()), x + PAGE_W - 8, y, RESONANT);
        hot(x, y - 1, PAGE_W - 6, 10, null, List.of(tr("home_tip")));
    }

    private static List<Component> roomTip(LedgerView.HomeRoom r, int index) {
        List<Component> tip = new ArrayList<>();
        tip.add(roomName(r.type()));
        for (String p : r.problems()) tip.add(tr("lack." + p).copy().withStyle(ChatFormatting.RED));
        if (r.source().equals("judge")) tip.add(tr("room_judged").copy().withStyle(ChatFormatting.BLUE));
        if (r.source().equals("pending")) tip.add(tr("room_pending").copy().withStyle(ChatFormatting.GRAY));
        else tip.add(tr("room_dispute").copy().withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    // ---- The body --------------------------------------------------------------------------------------------

    /** x, y, w, h of each part in BodyPart order, as the HUD figure, drawn four times larger. */
    private static final int[][] BOXES = {{5, 0, 6, 6}, {5, 7, 6, 9}, {1, 7, 3, 9}, {12, 7, 3, 9}, {5, 17, 3, 10}, {8, 17, 3, 10}};

    private void body(GuiGraphics g) {
        BodySync s = BodyClientState.get();
        int x = lp(), y = pageTop();
        header(g, tr("body"), x, y);
        y += 20;
        if (!s.present()) {
            y = wrap(g, tr("no_limbs"), x, y, PAGE_W - 6, FADED) + 4;
        } else {
            int scale = 4, ox = x + (PAGE_W - 6 - 16 * scale) / 2, oy = y + 4;
            for (BodyPart part : BodyPart.values()) {
                int[] b = BOXES[part.ordinal()];
                int px = ox + b[0] * scale, py = oy + b[1] * scale, w = b[2] * scale, h = b[3] * scale;
                float f = s.fractions()[part.ordinal()];
                boolean broken = f <= 0.001f;
                g.fill(px - 1, py - 1, px + w + 1, py + h + 1, broken ? 0xFFB01010 : INK);
                g.fill(px, py, px + w, py + h, broken ? 0xFF401010 : BodyClient.tint(f));
                if ((s.bandaged() & (1 << part.ordinal())) != 0) g.fill(px, py + h / 2 - 2, px + w, py + h / 2 + 2, 0xFFF0F0E8);
                if ((s.splinted() & (1 << part.ordinal())) != 0) g.fill(px + w / 2 - 1, py, px + w / 2 + 1, py + h, 0xFF8B5A2B);
                hot(px, py, w, h, null, List.of(partLine(part, s)));
            }
        }

        x = rp();
        y = pageTop();
        header(g, tr("condition"), x, y);
        y += 20;
        if (s.present()) {
            for (BodyPart part : BodyPart.values()) {
                text(g, partLine(part, s), x, y, s.fractions()[part.ordinal()] < 0.5f ? RED_INK : INK);
                y += 10;
            }
            y += 4;
        }
        boolean any = false;
        for (Sickness k : Sickness.values()) {
            if ((s.sick() & (1 << k.ordinal())) == 0) continue;
            any = true;
            text(g, Component.translatable("exile_core.body.sickness." + k.id()), x, y, RED_INK);
            y += 10;
            y = wrap(g, tr("cure." + k.cure.name().toLowerCase(Locale.ROOT)), x + 4, y, PAGE_W - 10, FADED) + 2;
        }
        if (!any) y = wrap(g, tr("not_sick"), x, y, PAGE_W - 6, FADED) + 2;
        if (s.noSprint()) y = wrap(g, tr("no_sprint"), x, y + 2, PAGE_W - 6, RED_INK);
    }

    private static Component partLine(BodyPart part, BodySync s) {
        int pct = Math.round(s.fractions()[part.ordinal()] * 100);
        MutableComponent c = Component.translatable("exile_core.ledger.part", Component.translatable("exile_core.body.part." + part.id()), pct).copy();
        if ((s.bandaged() & (1 << part.ordinal())) != 0) c.append(Component.translatable("exile_core.ledger.bandaged"));
        if ((s.splinted() & (1 << part.ordinal())) != 0) c.append(Component.translatable("exile_core.ledger.splinted"));
        return c;
    }

    // ---- Input -----------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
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
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        turn(scrollY < 0 ? 1 : -1);
        return true;
    }

    private void turn(int dir) {
        int n = Spread.values().length;
        turnTo(Spread.values()[Math.floorMod(spread.ordinal() + dir, n)], null);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (LedgerClient.OPEN.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) { turn(1); return true; }
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) { turn(-1); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
