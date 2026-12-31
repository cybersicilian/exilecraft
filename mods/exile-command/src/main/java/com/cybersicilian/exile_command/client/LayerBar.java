package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.CommandStrip.*;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.client.CommandStrip.Tool;
import com.cybersicilian.exile_command.client.TownPage.Tab;
import com.cybersicilian.exile_command.net.DefenceView;
import com.cybersicilian.exile_command.net.TownView;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Field tools, ledgers and map layers. Persistent readouts take the player straight to the matching table. */
final class LayerBar {
    private final TacticalScreen screen;
    private int width = -1;
    private CommandStrip strip;

    LayerBar(TacticalScreen screen) { this.screen = screen; }

    private CommandStrip grid() {
        if (width != screen.width) {
            width = screen.width;
            strip = CommandStrip.fit(width, screen.planning);
        }
        return strip;
    }

    private int y0() { return screen.height - TableWindow.STRIP; }

    boolean contains(double x, double y) {
        return !screen.ground.showing() && x >= LEFT && x < LEFT + grid().width() && y >= y0() && y < y0() + HEIGHT;
    }

    private static Tab page(Tool tool) {
        return switch (tool) {
            case CAMP, MOOD, TIER -> Tab.CAMP;
            case ZONES -> Tab.ZONES;
            case WORKERS, PEOPLE -> Tab.WORKERS;
            case JOBS -> Tab.JOBS;
            case GOODS -> Tab.GOODS;
            case BEDS -> Tab.ROOMS;
            case WORKS -> Tab.WORKS;
            default -> null;
        };
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        var tool = grid().at(x);
        if (button != 0 || tool == null) return true;
        var page = page(tool);
        if (page != null) {
            if (screen.townPage.watching(page)) screen.townPage.close();
            else screen.townPage.openAt(page);
            return true;
        }
        switch (tool) {
            case TERRITORY -> TerritoryLayer.toggle();
            case WEAK -> DefenceLayer.toggle();
            case WATCH -> WatchTool.toggle();
            case TOWN -> TownLayer.toggle();
            case PAGE -> screen.townPage.toggle();
            case TOOL, GUARDS, POSTS, SAFETY -> screen.watch.pickUp(!screen.watch.posting);
            case TRADE -> screen.trade.toggle();
            case BUILD -> screen.tool(GLFW.GLFW_KEY_N);
            case WALLS -> screen.tool(GLFW.GLFW_KEY_C);
            case PAINT -> screen.tool(GLFW.GLFW_KEY_K);
            default -> { }
        }
        return true;
    }

    private boolean lit(Tool tool) {
        var page = page(tool);
        if (page != null) return !tool.metric() && screen.townPage.watching(page);
        return switch (tool) {
            case TERRITORY -> TerritoryLayer.shown();
            case WEAK -> DefenceLayer.shown();
            case WATCH -> WatchTool.shown();
            case TOWN -> TownLayer.shown();
            case TOOL -> screen.watch.posting;
            case TRADE -> screen.trade.open;
            case PAGE -> screen.townPage.open;
            case BUILD -> screen.stamps.open;
            case WALLS -> screen.plans.open;
            case PAINT -> screen.districts.open;
            default -> false;
        };
    }

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        var grid = grid();
        int y = y0(), x = LEFT + PAD;
        var hover = contains(mouseX, mouseY) ? grid.at(mouseX) : null;
        g.fill(LEFT, y, LEFT + grid.width(), y + HEIGHT, BG);
        g.renderOutline(LEFT, y, grid.width(), HEIGHT, SEAM);
        var view = UnitBook.defence();
        var town = TownLayer.view().figures();
        for (var tool : grid.tools()) {
            int w = grid.span(tool);
            boolean active = lit(tool);
            if (active || tool == hover) {
                g.fill(x, y + 1, x + w - 1, y + HEIGHT - 1, active ? SELECT : HEAD);
                g.fill(x + 1, y + HEIGHT - 3, x + w - 2, y + HEIGHT - 1, active ? GOLD : SEAM);
            }
            if (tool == Tool.PAGE || tool == Tool.WALLS || tool == Tool.GUARDS || tool == Tool.PEOPLE)
                g.fill(x - 1, y + 4, x, y + HEIGHT - 4, SEAM);
            if (tool.metric()) figure(g, font, tool, view, town, x, y, w);
            else if (w > grid.cell()) {
                var tab = page(tool);
                var title = tab == null ? word(tool == Tool.PAINT ? "paint" : "place") : word("short." + tab.id);
                tool.glyph.draw(g, x + 4, y + 5);
                label(g, font, title.getString(), x + 18, y + 7, w - 20, active ? GOLD : INK);
            } else tool.glyph.draw(g, x + (w - 12) / 2, y + 5);
            x += w;
        }
        if (hover != null) g.renderComponentTooltip(font, tip(hover, view, town), mouseX, mouseY);
    }

    private static void figure(GuiGraphics g, Font font, Tool tool, DefenceView v, TownView.Figures t,
                               int x, int y, int width) {
        var ward = v.ward();
        String value = switch (tool) {
            case GUARDS -> ward.guards() + "/" + ward.wanted();
            case POSTS -> (v.posts().size() - v.unmanned()) + "/" + v.posts().size();
            case SAFETY -> ward.safety() < 0 ? "?" : Integer.toString(ward.safety());
            case PEOPLE -> TownBar.Figure.PEOPLE.value(t);
            case BEDS -> TownBar.Figure.BED_SPACE.value(t);
            case MOOD -> TownBar.Figure.MOOD.value(t);
            case TIER -> t.tier().isEmpty() ? "?" : Integer.toString(tierNumber(t.tier()));
            default -> "";
        };
        int color = switch (tool) {
            case GUARDS -> ward.guards() < ward.wanted() ? WARN : INK;
            case POSTS -> v.unmanned() > 0 ? WARN : INK;
            case MOOD -> tone(t.mood());
            case BEDS -> TownBar.Figure.BED_SPACE.color(t);
            case SAFETY -> tone(ward.safety());
            default -> INK;
        };
        if (font.width(value) + 16 > width) {
            tool.glyph.draw(g, x + (width - 12) / 2, y + 1);
            String shortValue = value.contains("/") ? value.substring(0, value.indexOf('/')) : value;
            if (font.width(shortValue) > width - 1) shortValue = "…";
            g.drawString(font, shortValue, x + (width - font.width(shortValue)) / 2, y + 13, color, false);
        } else {
            int left = x + (width - 14 - font.width(value)) / 2;
            tool.glyph.draw(g, left, y + 6);
            g.drawString(font, value, left + 14, y + 7, color, false);
        }
    }

    private static List<Component> tip(Tool tool, DefenceView v, TownView.Figures t) {
        if (tool == Tool.PEOPLE) return TownBar.Figure.PEOPLE.describe(t);
        if (tool == Tool.BEDS) return TownBar.Figure.BED_SPACE.describe(t);
        if (tool == Tool.MOOD) return TownBar.Figure.MOOD.describe(t);
        if (tool == Tool.TIER) return TownBar.Figure.RANK.describe(t);
        if (page(tool) != null) return TownBar.describe(page(tool));
        var w = v.ward();
        Component hint = switch (tool) {
            case TERRITORY -> Component.translatable("layers.exile_command.territory");
            case WEAK -> Component.translatable("layers.exile_command.weak_points");
            case WATCH -> Component.translatable("layers.exile_command.watch");
            case TOWN -> Component.translatable("layers.exile_command.town");
            case TOOL -> Component.translatable("layers.exile_command.posts_tool");
            case TRADE -> Component.translatable("layers.exile_command.trade");
            case PAGE -> Component.translatable("layers.exile_command.town_page");
            case BUILD -> Component.translatable("city.exile_command.build_help");
            case WALLS -> Component.translatable("city.exile_command.walls");
            case PAINT -> Component.translatable("city.exile_command.districts");
            case GUARDS -> Component.translatable("layers.exile_command.guards", w.guards(), w.wanted());
            case POSTS -> Component.translatable("layers.exile_command.posts", v.posts().size() - v.unmanned(), v.posts().size());
            case SAFETY -> w.safety() < 0 ? Component.translatable("layers.exile_command.safety_unknown")
                    : Component.translatable("layers.exile_command.safety", w.safety());
            default -> Component.empty();
        };
        return List.of(hint);
    }

    static int tierNumber(String tier) {
        return switch (tier) {
            case "village" -> 2;
            case "town" -> 3;
            case "city" -> 4;
            default -> 1;
        };
    }
}
