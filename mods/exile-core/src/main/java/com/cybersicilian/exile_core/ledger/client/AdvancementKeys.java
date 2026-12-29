package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Step;
import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Tab;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Keyboard focus stays inside the chosen part of the spread until Escape or a pointer press. */
final class AdvancementKeys {
    private enum Area { BOOK, LIST, MAP, SEARCH }
    private Area area = Area.BOOK;
    private List<Tab> tabs = List.of();
    private List<Step> steps = List.of();
    private Step selected;
    private int row;
    private boolean reveal;

    void frame(List<Tab> tabs, List<Step> steps, Step selected, Tab open) {
        this.tabs = tabs;
        this.steps = steps;
        this.selected = selected;
        if (!list()) row = tabs.indexOf(open);
        row = Math.clamp(row, 0, tabs.size() - 1);
    }

    boolean list() { return area == Area.LIST; }
    boolean map() { return area == Area.MAP; }
    void reset() { area = Area.BOOK; }

    int cursor(ListScroll scroll, int rows) {
        if (reveal) scroll.reveal(row, rows);
        reveal = false;
        return list() ? row : -1;
    }

    boolean press(int key, AdvancementSearch search, Consumer<Tab> open, Consumer<Step> pick, Runnable locate) {
        if (tabs.isEmpty()) return false;
        if (key == GLFW.GLFW_KEY_F && Screen.hasControlDown()) {
            area = Area.SEARCH;
            search.focus(true);
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            if (search.focused()) area = Area.SEARCH;
            boolean reverse = Screen.hasShiftDown();
            area = switch (area) {
                case SEARCH, BOOK -> reverse ? Area.MAP : Area.LIST;
                case LIST -> reverse ? Area.SEARCH : Area.MAP;
                case MAP -> reverse ? Area.LIST : Area.SEARCH;
            };
            search.focus(area == Area.SEARCH);
            reveal = true;
            if (map()) locate.run();
            return true;
        }
        if (search.focused()) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE && area != Area.BOOK) {
            reset();
            return true;
        }
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        int dy = key == GLFW.GLFW_KEY_UP ? -1 : key == GLFW.GLFW_KEY_DOWN ? 1 : 0;
        if (list() && !search.active()) {
            if (enter) open.accept(tabs.get(row));
            else if (dy == 0) return false;
            else row = Math.clamp(row + dy, 0, tabs.size() - 1);
            reveal = true;
            return true;
        }
        if (!map()) return false;
        if (enter) { pick.accept(selected); return true; }
        int dx = key == GLFW.GLFW_KEY_LEFT ? -1 : key == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
        if (dy == 0 && dx == 0) return false;
        // Horizontal keys follow actual edges. Vertical keys reach every sibling, even on separate forks.
        Step best = null;
        float distance = Float.MAX_VALUE;
        for (Step s : steps) {
            float y = s.display().getY() - selected.display().getY();
            if (dx < 0 && selected.node().parent() != s.node()) continue;
            if (dx > 0 && s.node().parent() != selected.node()) continue;
            if (dy != 0 && (s.display().getX() != selected.display().getX() || dy * y <= 0)) continue;
            if (Math.abs(y) < distance) { best = s; distance = Math.abs(y); }
        }
        if (best != null) pick.accept(best);
        return true;
    }
}
