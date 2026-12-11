package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.DefenceView;
import com.cybersicilian.exile_command.net.TownView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The view's strategy bar, bottom left: one click per layer, lit while it shows (the town's edge, T; the weak points,
 * L; the guard posts, G; the town's stations and rooms, Y, #2440), then the posts tool and the trade page (M, #1926),
 * then the town's watch as its books see it: guards on watch against guards wanted, posts manned against posts set,
 * and the safety its people feel (green from 60, amber from 35, red below); then the town itself: people against free
 * beds, mood, and its tier (the next tier's lacks on hover). Clicking the watch's figures picks the posts tool up, the town's figures show its layer.
 * Words wait on hover.
 */
final class LayerBar {
    private static final int CELL = 18, PAD = 3, H = 22, FIGURE = 30;
    private static final int BG = 0xB0101418, LIT = 0x60FFD27F, HOVER = 0x30FFFFFF, TEXT = 0xFFE8E8E8, SHORT = 0xFFFFB030,
            SAFE = 0xFF55DD55, UNEASY = 0xFFFFB030, AFRAID = 0xFFFF5050;
    private static final int TERRITORY = 0, WEAK = 1, WATCH = 2, TOWN = 3, TOOL = 4, TRADE = 5, PAGE = 6, GUARDS = 7,
            POSTS = 8, SAFETY = 9, PEOPLE = 10, MOOD = 11, TIER = 12, NONE = -1;
    private static final int TOGGLES = 7, FIGURES = 6;

    private final TacticalScreen screen;

    LayerBar(TacticalScreen screen) {
        this.screen = screen;
    }

    private int y0() {
        return screen.height - H - 6;
    }

    private int width() {
        return PAD * 2 + TOGGLES * CELL + FIGURES * FIGURE;
    }

    /** Cell under (x, y): the seven buttons, then the six figures. */
    private int cellAt(double x, double y) {
        int x0 = 6 + PAD;
        if (y < y0() + 2 || y >= y0() + 2 + CELL || x < x0) return NONE;
        int dx = (int) (x - x0);
        if (dx < TOGGLES * CELL) return dx / CELL;
        int f = (dx - TOGGLES * CELL) / FIGURE;
        return f < FIGURES ? GUARDS + f : NONE;
    }

    boolean contains(double x, double y) {
        return x >= 6 && x < 6 + width() && y >= y0() && y < y0() + H;
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        switch (cellAt(x, y)) {
            case TERRITORY -> TerritoryLayer.toggle();
            case WEAK -> DefenceLayer.toggle();
            case WATCH -> WatchTool.toggle();
            case TOWN -> TownLayer.toggle();
            case PAGE, PEOPLE, MOOD, TIER -> screen.townPage.toggle();
            case TOOL, GUARDS, POSTS, SAFETY -> screen.watch.pickUp(!screen.watch.posting);
            case TRADE -> screen.trade.toggle();
            default -> {
            }
        }
        return true;
    }

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int x = 6, y = y0();
        g.fill(x, y, x + width(), y + H, BG);
        boolean[] lit = {TerritoryLayer.shown(), DefenceLayer.shown(), WatchTool.shown(), TownLayer.shown(), screen.watch.posting,
                screen.trade.open, screen.townPage.open};
        ItemStack[] icons = {new ItemStack(Items.FILLED_MAP), new ItemStack(Items.CRACKED_STONE_BRICKS), new ItemStack(Items.SPYGLASS),
                new ItemStack(Items.BELL), new ItemStack(Items.ARMOR_STAND), new ItemStack(Items.BARREL), new ItemStack(Items.BOOK)};
        int hovered = cellAt(mouseX, mouseY);
        for (int i = 0; i < TOGGLES; i++) {
            int cx = x + PAD + i * CELL;
            if (lit[i]) g.fill(cx - 1, y + 1, cx + 17, y + 19, LIT);
            else if (hovered == i) g.fill(cx - 1, y + 1, cx + 17, y + 19, HOVER);
            g.renderItem(icons[i], cx, y + 2);
        }
        DefenceView v = UnitBook.defence();
        DefenceView.Ward w = v.ward();
        int fx = x + PAD + TOGGLES * CELL;
        figure(g, font, new ItemStack(Items.IRON_HELMET), w.guards() + "/" + w.wanted(), fx, y, w.guards() < w.wanted() ? SHORT : TEXT);
        int manned = v.posts().size() - v.unmanned();
        figure(g, font, new ItemStack(Items.ARMOR_STAND), manned + "/" + v.posts().size(), fx + FIGURE, y, v.unmanned() > 0 ? SHORT : TEXT);
        String safety = w.safety() < 0 ? "?" : Integer.toString(w.safety());
        int sc = w.safety() < 0 ? TEXT : w.safety() >= 60 ? SAFE : w.safety() >= 35 ? UNEASY : AFRAID;
        figure(g, font, new ItemStack(Items.SHIELD), safety, fx + 2 * FIGURE, y, sc);
        TownView.Figures t = TownLayer.view().figures();
        figure(g, font, new ItemStack(Items.WHITE_BED), t.people() + "/" + t.freeBeds(), fx + 3 * FIGURE, y, t.freeBeds() == 0 ? SHORT : TEXT);
        int mc = t.mood() < 0 ? TEXT : t.mood() >= 60 ? SAFE : t.mood() >= 35 ? UNEASY : AFRAID;
        figure(g, font, new ItemStack(Items.CAKE), t.mood() < 0 ? "?" : Integer.toString(t.mood()), fx + 4 * FIGURE, y, mc);
        figure(g, font, new ItemStack(Items.BELL), t.tier().isEmpty() ? "?" : Integer.toString(tierNumber(t.tier())), fx + 5 * FIGURE, y, TEXT);
        tooltip(g, font, v, hovered, mouseX, mouseY);
    }

    private static void figure(GuiGraphics g, Font font, ItemStack icon, String n, int x, int y, int color) {
        DefenceIcons.small(g, icon, x, y + 7);
        g.drawString(font, n, x + 10, y + 7, color);
    }

    private static void tooltip(GuiGraphics g, Font font, DefenceView v, int cell, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        DefenceView.Ward w = v.ward();
        switch (cell) {
            case TERRITORY -> tip.add(Component.translatable("layers.exile_command.territory"));
            case WEAK -> tip.add(Component.translatable("layers.exile_command.weak_points"));
            case WATCH -> tip.add(Component.translatable("layers.exile_command.watch"));
            case TOWN -> tip.add(Component.translatable("layers.exile_command.town"));
            case PEOPLE, MOOD, TIER -> townTip(tip, TownLayer.view().figures(), cell);
            case TOOL -> tip.add(Component.translatable("layers.exile_command.posts_tool"));
            case TRADE -> tip.add(Component.translatable("layers.exile_command.trade"));
            case PAGE -> tip.add(Component.translatable("layers.exile_command.town_page"));
            case GUARDS -> tip.add(Component.translatable("layers.exile_command.guards", w.guards(), w.wanted()));
            case POSTS -> tip.add(Component.translatable("layers.exile_command.posts", v.posts().size() - v.unmanned(), v.posts().size()));
            case SAFETY -> tip.add(w.safety() < 0 ? Component.translatable("layers.exile_command.safety_unknown")
                    : Component.translatable("layers.exile_command.safety", w.safety()));
            default -> {
                return;
            }
        }
        g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    /** The town figures' hover: people and beds, mood, or the tier with what the next one lacks. */
    private static void townTip(List<Component> tip, TownView.Figures t, int cell) {
        switch (cell) {
            case PEOPLE -> tip.add(Component.translatable("layers.exile_command.people", t.people(), t.freeBeds()));
            case MOOD -> tip.add(t.mood() < 0 ? Component.translatable("layers.exile_command.mood_unknown")
                    : Component.translatable("layers.exile_command.mood", t.mood()));
            default -> {
                if (t.tier().isEmpty()) {
                    tip.add(Component.translatable("layers.exile_command.tier_unknown"));
                    return;
                }
                tip.add(Component.translatable("layers.exile_command.tier", Component.translatable("layers.exile_command.tier_name." + t.tier())));
                if (t.next().isEmpty()) return;
                tip.add(Component.translatable("layers.exile_command.next_tier", Component.translatable("layers.exile_command.tier_name." + t.next())));
                if (t.lacksPeople() > 0) tip.add(Component.translatable("layers.exile_command.lacks_people", t.lacksPeople()));
                for (String f : t.lacks()) tip.add(Component.translatable("layers.exile_command.lacks_feature", Component.translatable("layers.exile_command.feature." + f)));
            }
        }
    }

    /** A tier's place in the ladder, 1 for a hamlet. */
    static int tierNumber(String tier) {
        return switch (tier) {
            case "village" -> 2;
            case "town" -> 3;
            case "city" -> 4;
            default -> 1;
        };
    }
}
