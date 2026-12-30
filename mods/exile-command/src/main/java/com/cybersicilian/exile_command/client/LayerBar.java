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
import org.lwjgl.glfw.GLFW;

/**
 * The view's strategy bar, bottom left: one click per layer, lit while it shows (the town's edge, T; the weak points,
 * L; the guard posts, G; the town's stations and rooms, Y, #2440), then the posts tool and the trade page (M, #1926),
 * then the town's watch as its books see it: guards on watch against guards wanted, posts manned against posts set,
 * and the safety its people feel (green from 60, amber from 35, red below); then the town itself: people against free
 * beds, mood, and its tier (the next tier's lacks on hover). Clicking the watch's figures picks the posts tool up, the town's figures show its layer.
 * Words wait on hover.
 */
final class LayerBar {
    private static final int CELL = 18, PAD = 3, H = 22;
    private static final int BG = 0xB0101418, LIT = 0x60FFD27F, HOVER = 0x30FFFFFF, TEXT = 0xFFE8E8E8, SHORT = 0xFFFFB030,
            SAFE = 0xFF55DD55, UNEASY = 0xFFFFB030, AFRAID = 0xFFFF5050;
    private static final int TERRITORY = 0, WEAK = 1, WATCH = 2, TOWN = 3, TOOL = 4, TRADE = 5, PAGE = 6,
            BUILD = 7, DISTRICTS = 8, WALLS = 9, WORKS = 10, GUARDS = 11, POSTS = 12,
            SAFETY = 13, PEOPLE = 14, MOOD = 15, TIER = 16, NONE = -1;
    private static final int TOGGLES = 11, FIGURES = 6;
    private static final int CAMP = 17;
    private static final int[] CIVIC = {CAMP, DISTRICTS, BUILD, WORKS, PAGE, TOWN, TERRITORY};

    private final TacticalScreen screen;

    LayerBar(TacticalScreen screen) {
        this.screen = screen;
    }

    private int y0() {
        return screen.height - TableWindow.STRIP;
    }

    private int figureWidth() {
        return Math.clamp((screen.width - 24 - PAD * 2 - TOGGLES * CELL) / FIGURES, 15, 42);
    }

    private int width() {
        if (screen.planning) return PAD * 2 + CIVIC.length * CELL;
        return PAD * 2 + TOGGLES * CELL + FIGURES * figureWidth();
    }

    /** Cell under (x, y): the tool buttons, then the six figures. */
    private int cellAt(double x, double y) {
        int x0 = 6 + PAD;
        if (y < y0() + 2 || y >= y0() + 2 + CELL || x < x0) return NONE;
        int dx = (int) (x - x0);
        if (screen.planning) return dx < CIVIC.length * CELL ? CIVIC[dx / CELL] : NONE;
        if (dx < TOGGLES * CELL) return dx / CELL;
        int f = (dx - TOGGLES * CELL) / figureWidth();
        return f < FIGURES ? GUARDS + f : NONE;
    }

    boolean contains(double x, double y) {
        return x >= 6 && x < 6 + width() && y >= y0() && y < y0() + H;
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        switch (cellAt(x, y)) {
            case CAMP -> screen.townPage.camp();
            case TERRITORY -> TerritoryLayer.toggle();
            case WEAK -> DefenceLayer.toggle();
            case WATCH -> WatchTool.toggle();
            case TOWN -> TownLayer.toggle();
            case PAGE, PEOPLE, MOOD, TIER -> screen.townPage.toggle();
            case TOOL, GUARDS, POSTS, SAFETY -> screen.watch.pickUp(!screen.watch.posting);
            case TRADE -> screen.trade.toggle();
            case BUILD -> screen.tool(GLFW.GLFW_KEY_N);
            case WALLS -> screen.tool(GLFW.GLFW_KEY_C);
            case DISTRICTS -> screen.tool(GLFW.GLFW_KEY_K);
            case WORKS -> screen.townPage.toggleWorks();
            default -> {
            }
        }
        return true;
    }

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int x = 6, y = y0();
        g.fill(x, y, x + width(), y + H, BG);
        boolean[] lit = {TerritoryLayer.shown(), DefenceLayer.shown(), WatchTool.shown(), TownLayer.shown(), screen.watch.posting,
                screen.trade.open, screen.townPage.open, screen.stamps.open, screen.districts.open, screen.plans.open,
                screen.townPage.watchingWorks()};
        ItemStack[] icons = {new ItemStack(Items.FILLED_MAP), new ItemStack(Items.CRACKED_STONE_BRICKS), new ItemStack(Items.SPYGLASS),
                new ItemStack(Items.BELL), new ItemStack(Items.ARMOR_STAND), new ItemStack(Items.BARREL), new ItemStack(Items.BOOK),
                new ItemStack(Items.OAK_DOOR), new ItemStack(Items.WHEAT), new ItemStack(Items.STONE_BRICK_WALL),
                new ItemStack(Items.SCAFFOLDING)};
        int hovered = cellAt(mouseX, mouseY);
        for (int i = 0; i < (screen.planning ? CIVIC.length : TOGGLES); i++) {
            int cx = x + PAD + i * CELL;
            int which = screen.planning ? CIVIC[i] : i;
            boolean on = which == CAMP ? screen.townPage.watchingCamp() : lit[which];
            if (on) g.fill(cx - 1, y + 1, cx + 17, y + 19, LIT);
            else if (hovered == which) g.fill(cx - 1, y + 1, cx + 17, y + 19, HOVER);
            g.renderItem(which == CAMP ? new ItemStack(Items.CAMPFIRE) : icons[which], cx, y + 2);
            if (on) g.fill(cx, y + H - 3, cx + 16, y + H - 1, SHORT);
        }
        DefenceView v = UnitBook.defence();
        if (screen.planning) {
            tooltip(g, font, v, hovered, mouseX, mouseY);
            return;
        }
        DefenceView.Ward w = v.ward();
        int fx = x + PAD + TOGGLES * CELL;
        figure(g, font, new ItemStack(Items.IRON_HELMET), w.guards() + "/" + w.wanted(), fx, y, w.guards() < w.wanted() ? SHORT : TEXT);
        int manned = v.posts().size() - v.unmanned();
        figure(g, font, new ItemStack(Items.ARMOR_STAND), manned + "/" + v.posts().size(), fx + figureWidth(), y, v.unmanned() > 0 ? SHORT : TEXT);
        String safety = w.safety() < 0 ? "?" : Integer.toString(w.safety());
        int sc = w.safety() < 0 ? TEXT : w.safety() >= 60 ? SAFE : w.safety() >= 35 ? UNEASY : AFRAID;
        figure(g, font, new ItemStack(Items.SHIELD), safety, fx + 2 * figureWidth(), y, sc);
        TownView.Figures t = TownLayer.view().figures();
        figure(g, font, new ItemStack(Items.WHITE_BED), t.people() + "/" + t.freeBeds(), fx + 3 * figureWidth(), y, t.freeBeds() == 0 ? SHORT : TEXT);
        int mc = t.mood() < 0 ? TEXT : t.mood() >= 60 ? SAFE : t.mood() >= 35 ? UNEASY : AFRAID;
        figure(g, font, new ItemStack(Items.CAKE), t.mood() < 0 ? "?" : Integer.toString(t.mood()), fx + 4 * figureWidth(), y, mc);
        figure(g, font, new ItemStack(Items.BELL), t.tier().isEmpty() ? "?" : Integer.toString(tierNumber(t.tier())), fx + 5 * figureWidth(), y, TEXT);
        tooltip(g, font, v, hovered, mouseX, mouseY);
    }

    private void figure(GuiGraphics g, Font font, ItemStack icon, String n, int x, int y, int color) {
        int width = figureWidth();
        if (font.width(n) + 11 > width) {
            DefenceIcons.small(g, icon, x + (width - 8) / 2, y + 1);
            String compact = n.contains("/") ? n.substring(0, n.indexOf('/')) : n;
            g.drawCenteredString(font, font.plainSubstrByWidth(compact, width), x + width / 2, y + 11, color);
        } else {
            DefenceIcons.small(g, icon, x, y + 7);
            g.drawString(font, n, x + 10, y + 7, color);
        }
    }

    private static void tooltip(GuiGraphics g, Font font, DefenceView v, int cell, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        DefenceView.Ward w = v.ward();
        switch (cell) {
            case CAMP -> tip.add(CampTab.text("roster"));
            case TERRITORY -> tip.add(Component.translatable("layers.exile_command.territory"));
            case WEAK -> tip.add(Component.translatable("layers.exile_command.weak_points"));
            case WATCH -> tip.add(Component.translatable("layers.exile_command.watch"));
            case TOWN -> tip.add(Component.translatable("layers.exile_command.town"));
            case PEOPLE, MOOD, TIER -> townTip(tip, TownLayer.view().figures(), cell);
            case TOOL -> tip.add(Component.translatable("layers.exile_command.posts_tool"));
            case TRADE -> tip.add(Component.translatable("layers.exile_command.trade"));
            case PAGE -> tip.add(Component.translatable("layers.exile_command.town_page"));
            case BUILD -> tip.add(Component.translatable("city.exile_command.build_help"));
            case WALLS -> tip.add(Component.translatable("city.exile_command.walls"));
            case DISTRICTS -> tip.add(Component.translatable("city.exile_command.districts"));
            case WORKS -> tip.add(Component.translatable("city.exile_command.works"));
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
