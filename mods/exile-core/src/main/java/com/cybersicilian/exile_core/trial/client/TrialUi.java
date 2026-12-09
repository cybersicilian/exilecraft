package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.trial.TrialView;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** The trial screen's drawing kit, in the Dusk look: click spots, buttons, steppers, table heads and rows. */
final class TrialUi {
    private TrialUi() {}

    static final int ROW = 12, BUTTON_H = 11;
    static final int TEXT = DuskArt.opaque(Dusk.TEXT), MUTED = DuskArt.opaque(Dusk.MUTED), HEAD = DuskArt.opaque(Dusk.HEADING),
            GILT = DuskArt.opaque(Dusk.GILT), GILT_HI = DuskArt.opaque(Dusk.GILT_HI), BAD = DuskArt.opaque(Dusk.HEALTH),
            GOOD = DuskArt.opaque(Dusk.UNCOMMON), EDGE = DuskArt.opaque(Dusk.SLOT_EDGE), SLOT = DuskArt.opaque(Dusk.SLOT),
            STRIPE = DuskArt.argb(Dusk.SLOT_HI, 150), HOVER = DuskArt.argb(Dusk.BUTTON_LIT, 200);

    /** What a tab draws with this frame: the pen, the mouse, the click spots and the server's latest view. */
    record Ctx(GuiGraphics g, Font font, int mx, int my, Spots spots, TrialView view) {
        boolean over(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    /** The spots this frame answers: a left click, a right click and a tooltip each (any may be absent). */
    static final class Spots implements BestiaryPage.Hot {
        private record Spot(int x, int y, int w, int h, @Nullable Runnable left, @Nullable Runnable right, @Nullable List<Component> tip) {
            boolean holds(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
        }

        private final List<Spot> spots = new ArrayList<>();
        /** The item under the mouse this frame, shown with its own tooltip. */
        @Nullable ItemStack item;

        @Override
        public void add(int x, int y, int w, int h, @Nullable Runnable click, @Nullable List<Component> tip) {
            spots.add(new Spot(x, y, w, h, click, null, tip));
        }

        void add(int x, int y, int w, int h, @Nullable Runnable left, @Nullable Runnable right, @Nullable List<Component> tip) {
            spots.add(new Spot(x, y, w, h, left, right, tip));
        }

        void clear() {
            spots.clear();
            item = null;
        }

        /** Runs the topmost spot under the mouse that answers {@code button} (0 left, 1 right). */
        boolean click(double mx, double my, int button) {
            for (int i = spots.size() - 1; i >= 0; i--) {
                Spot s = spots.get(i);
                Runnable run = button == 1 ? s.right() : s.left();
                if (run != null && s.holds(mx, my)) {
                    run.run();
                    return true;
                }
            }
            return false;
        }

        @Nullable List<Component> tip(double mx, double my) {
            for (int i = spots.size() - 1; i >= 0; i--) {
                Spot s = spots.get(i);
                if (s.tip() != null && s.holds(mx, my)) return s.tip();
            }
            return null;
        }
    }

    static List<Component> tip(String... lines) {
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            out.add(i == 0 ? Component.literal(lines[i]) : Component.literal(lines[i]).withStyle(s -> s.withColor(Dusk.MUTED)));
        }
        return out;
    }

    /** A tooltip: a heading, then {@code body} wrapped to {@code width} in muted ink. */
    static List<Component> tip(Font font, String heading, String body, int width) {
        List<Component> out = new ArrayList<>(List.of(Component.literal(heading)));
        for (FormattedText line : font.getSplitter().splitLines(body, width, Style.EMPTY)) {
            out.add(Component.literal(line.getString()).withStyle(s -> s.withColor(Dusk.MUTED)));
        }
        return out;
    }

    /** A Dusk button with a word on it; lit when it is the one chosen. Returns its width. */
    static int button(Ctx c, int x, int y, String label, boolean lit, @Nullable List<Component> tip, Runnable click) {
        int w = c.font().width(label) + 8;
        boolean hover = c.over(x, y, w, BUTTON_H);
        c.g().fill(x, y, x + w, y + BUTTON_H, lit || hover ? GILT : EDGE);
        c.g().fill(x + 1, y + 1, x + w - 1, y + BUTTON_H - 1, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : hover ? Dusk.BUTTON : Dusk.SLOT));
        c.g().drawString(c.font(), label, x + 4, y + 2, lit || hover ? GILT_HI : TEXT, false);
        c.spots().add(x, y, w, BUTTON_H, click, null, tip);
        return w;
    }

    /** A switch: a lamp and its word, lit gilt when on. Returns its width. */
    static int toggle(Ctx c, int x, int y, String label, boolean on, List<Component> tip, Runnable flip) {
        int w = c.font().width(label) + 16;
        boolean hover = c.over(x, y, w, BUTTON_H);
        c.g().fill(x, y, x + w, y + BUTTON_H, on || hover ? GILT : EDGE);
        c.g().fill(x + 1, y + 1, x + w - 1, y + BUTTON_H - 1, DuskArt.opaque(on ? Dusk.BUTTON_LIT : Dusk.SLOT));
        DuskArt.diamond(c.g(), x + 6, y + 5, 3, on ? GOOD : DuskArt.opaque(Dusk.MARK));
        c.g().drawString(c.font(), label, x + 12, y + 2, on ? GILT_HI : MUTED, false);
        c.spots().add(x, y, w, BUTTON_H, flip, null, tip);
        return w;
    }

    /** A number with − and + beside it; shift moves ten, and the wheel over it moves one. Returns its width. */
    static int stepper(Ctx c, int x, int y, int value, int min, int max, IntConsumer set) {
        int w = 46;
        boolean shift = Screen.hasShiftDown();
        int step = shift ? 10 : 1;
        mark(c, x, y, "-", value > min, () -> set.accept(Mth.clamp(value - step, min, max)));
        String n = Integer.toString(value);
        c.g().drawString(c.font(), n, x + 23 - c.font().width(n) / 2, y + 2, TEXT, false);
        mark(c, x + w - 11, y, "+", value < max, () -> set.accept(Mth.clamp(value + step, min, max)));
        c.spots().add(x + 11, y, w - 22, BUTTON_H, null, null, tip("Shift: ten at a time"));
        return w;
    }

    private static void mark(Ctx c, int x, int y, String m, boolean live, Runnable click) {
        boolean hover = live && c.over(x, y, BUTTON_H, BUTTON_H);
        c.g().fill(x, y, x + BUTTON_H, y + BUTTON_H, hover ? GILT : EDGE);
        c.g().fill(x + 1, y + 1, x + BUTTON_H - 1, y + BUTTON_H - 1, DuskArt.opaque(hover ? Dusk.BUTTON_LIT : Dusk.SLOT));
        c.g().drawString(c.font(), m, x + 6 - c.font().width(m) / 2, y + 2, live ? GILT : DuskArt.opaque(Dusk.MARK), false);
        if (live) c.spots().add(x, y, BUTTON_H, BUTTON_H, click, null, null);
    }

    /** A column of a table: its heading and where it starts, from the table's left. */
    record Col(String name, int at) {}

    static void head(Ctx c, int x, int y, int w, Col... cols) {
        for (Col col : cols) c.g().drawString(c.font(), col.name(), x + col.at(), y, HEAD, false);
        c.g().fill(x, y + 10, x + w, y + 11, DuskArt.argb(Dusk.LINE, 160));
    }

    /** A row's ground: striped, lit under the mouse. True when the mouse is on it. */
    static boolean row(Ctx c, int x, int y, int w, int i) {
        boolean hover = c.over(x, y, w, ROW);
        if (hover) c.g().fill(x, y, x + w, y + ROW, HOVER);
        else if (i % 2 == 1) c.g().fill(x, y, x + w, y + ROW, STRIPE);
        return hover;
    }

    /** Text cut to {@code w} with an ellipsis. */
    static void clip(Ctx c, String s, int x, int y, int w, int colour) {
        String shown = c.font().width(s) <= w ? s : c.font().plainSubstrByWidth(s, Math.max(0, w - c.font().width("…"))) + "…";
        c.g().drawString(c.font(), shown, x, y, colour, false);
    }

    /** A thin scroll bar for {@code n} rows from {@code from}, {@code rows} at a time. */
    static void bar(Ctx c, int x, int y, int h, int from, int rows, int n) {
        if (n <= rows) return;
        c.g().fill(x, y, x + 2, y + h, SLOT);
        int len = Math.max(8, h * rows / n), at = (h - len) * from / Math.max(1, n - rows);
        c.g().fill(x, y + at, x + 2, y + at + len, GILT);
    }
}
