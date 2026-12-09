package io.github.stainlessstasis.manifold.client.util;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.util.TextSearch;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static io.github.stainlessstasis.manifold.menu.GuiColors.*;

/**
 * A search line over a grid of picks, in the overlay's dark colours (#1752): the recipe picker, Satiscraftory's build menu.
 * A screen makes one, draws it where it wants it, lists what {@link #kept} gives back (for drawing and for its scroll
 * bounds alike), and hands over clicks and keys. Ctrl/Cmd+F goes to the line, a click on it too; Escape empties it, and
 * Enter or a click elsewhere leaves it. {@code changed} runs when the words change, so the screen scrolls back to the top
 * and drops its hover.
 */
public final class SearchLine<T> {
    /** Height the line takes over a grid, with its gap. */
    public static final int ROW = 14;
    private static final int LINE = 0xFF3A3A3A;

    private final Function<T, String> words;
    private final Runnable changed;
    private final Map<T, String> found = new IdentityHashMap<>();
    private final EditBox box;
    private TextSearch search = TextSearch.ALL;
    private int x, y, w;

    /** {@code words}: everything a row can be found by. */
    public SearchLine(Font font, Function<T, String> words, Runnable changed) {
        this.words = words;
        this.changed = changed;
        Component hint = Component.translatable(Manifold.MODID + ".search.hint");
        box = new EditBox(font, 0, 0, 0, 9, hint);
        box.setBordered(false);
        box.setTextShadow(false);
        box.setTextColor(HEADER_TEXT_COLOR);
        box.setMaxLength(40);
        box.setHint(hint.copy().withStyle(s -> s.withColor(TEXT_COLOR_DIM & 0xFFFFFF)));
        box.setResponder(typed -> {
            TextSearch next = TextSearch.of(typed);
            if (next.equals(search)) return;
            search = next;
            this.changed.run();
        });
    }

    /** Whether anything is typed. */
    public boolean active() { return !search.empty(); }

    /** The rows the words keep, in their own order; {@code all} itself while nothing is typed. */
    public List<T> kept(List<T> all) {
        if (search.empty()) return all;
        return all.stream().filter(row -> search.finds(found.computeIfAbsent(row, words))).toList();
    }

    /** Draws the line across {@code w} at (x, y): the words or the hint, an underline lit while typing, and a clear mark. */
    public void draw(GuiGraphics g, Font font, int x, int y, int w) {
        this.x = x;
        this.y = y;
        this.w = w;
        box.setX(x + 2);
        box.setY(y + 1);
        box.setWidth(w - 14);
        box.render(g, 0, 0, 0f);
        g.fill(x, y + 10, x + w, y + 11, box.isFocused() ? ACCENT_COLOR : LINE);
        if (!box.getValue().isEmpty()) g.drawString(font, "×", x + w - 8, y + 1, TEXT_COLOR_DIM, false);
    }

    /** What an empty grid says while the words keep nothing, centred at (cx, y). */
    public void drawNoneFound(GuiGraphics g, Font font, int cx, int y) {
        GuiRenderUtils.centeredText(g, font, Component.translatable(Manifold.MODID + ".search.none"), cx, y, TEXT_COLOR_DIM);
    }

    /** A click: on the clear mark empties the line, on the line focuses it, anywhere else leaves it. True when taken. */
    public boolean clicked(double mx, double my) {
        boolean on = ScreenUtils.isInside(mx, my, x, y - 1, w, 12);
        box.setFocused(on);
        if (on && !box.getValue().isEmpty() && mx >= x + w - 10) box.setValue("");
        return on;
    }

    /**
     * Keys go to the line while it is focused, so typing never closes the screen; Escape empties it first, then leaves it
     * to the screen. Ctrl/Cmd+F focuses it. True when the key was taken.
     */
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!box.isFocused()) {
            if (key != GLFW.GLFW_KEY_F || !Screen.hasControlDown()) return false;
            box.setFocused(true);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (box.getValue().isEmpty()) {
                box.setFocused(false);
                return false;
            }
            box.setValue("");
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) box.setFocused(false);
        else box.keyPressed(key, scan, modifiers);
        return true;
    }

    public boolean charTyped(char ch, int modifiers) { return box.isFocused() && box.charTyped(ch, modifiers); }
}
