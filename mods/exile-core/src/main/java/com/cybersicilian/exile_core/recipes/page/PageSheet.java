package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** What a recipe page is written on: its slots, words and drawings, in the order they were put down. */
public final class PageSheet {
    /** A drawing, from its own top left corner. */
    public interface Painter {
        void draw(GuiGraphics g, int mx, int my, float partial);
    }

    private interface Mark {
        void draw(GuiGraphics g, Font font, int mx, int my);
    }

    private record Note(int x, int y, int w, int h, List<Component> lines) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final int width, height;
    private final List<Mark> marks = new ArrayList<>();
    private final List<SlotMark> slots = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();

    public PageSheet(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth() { return width; }

    public int getHeight() { return height; }

    // ---- writing it --------------------------------------------------------------------------------------------

    /** A place for things, its 18 x 18 box's corner at {@code x, y}. */
    public SlotMark addSlot(Things things, int x, int y) {
        SlotMark s = new SlotMark(things, x, y);
        slots.add(s);
        marks.add(s);
        return s;
    }

    public void addText(Component text, int x, int y, int colour) { marks.add((g, font, mx, my) -> g.drawString(font, text, x, y, colour, false)); }

    public void addText(FormattedCharSequence text, int x, int y, int colour) {
        marks.add((g, font, mx, my) -> g.drawString(font, text, x, y, colour, false));
    }

    public void addDrawable(int x, int y, int w, int h, Painter painter) {
        marks.add((g, font, mx, my) -> {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            painter.draw(g, mx - x, my - y, 0);
            g.pose().popPose();
        });
    }

    /** Words for the mouse over a part of the page. */
    public void addTooltipText(List<Component> lines, int x, int y, int w, int h) { notes.add(new Note(x, y, w, h, lines)); }

    public void addTexture(Plate plate, int x, int y) { marks.add((g, font, mx, my) -> plate.draw(g, x, y)); }

    /** An ink arrow that fills over {@code ms}, again and again. */
    public void addFillingArrow(int x, int y, int ms) {
        addTexture(Plate.EMPTY_ARROW, x, y);
        marks.add((g, font, mx, my) -> Plate.FULL_ARROW.part(g, x, y, Util.getMillis() % ms / (float) ms, false));
    }

    /** A flame that burns down over {@code ms}, again and again. */
    public void addBurningFlame(int x, int y, int ms) {
        addTexture(Plate.EMPTY_FLAME, x, y);
        marks.add((g, font, mx, my) -> Plate.FULL_FLAME.part(g, x, y, 1 - Util.getMillis() % ms / (float) ms, true));
    }

    /** One place on the page. */
    public static final class SlotMark implements Mark {
        private final Things things;
        private final int x, y;
        private final List<Component> notes = new ArrayList<>();
        private boolean back = true, large, catalyst;

        private SlotMark(Things things, int x, int y) {
            this.things = things;
            this.x = x;
            this.y = y;
        }

        public SlotMark drawBack(boolean on) {
            back = on;
            return this;
        }

        /** A 26 x 26 box, for what a page is about. */
        public SlotMark large(boolean on) {
            large = on;
            return this;
        }

        /** Needed, not used up. */
        public SlotMark catalyst(boolean on) {
            catalyst = on;
            return this;
        }

        public SlotMark appendTooltip(Component line) {
            notes.add(line);
            return this;
        }

        private int size() { return large ? 26 : 18; }

        private boolean in(double mx, double my) { return mx >= x && mx < x + size() && my >= y && my < y + size(); }

        @Override
        public void draw(GuiGraphics g, Font font, int mx, int my) {
            if (back) (large ? Plate.LARGE_SLOT : Plate.SLOT).draw(g, x, y);
            Thing t = things.displayed().shown();
            if (t == null) return;
            int in = large ? 5 : 1;
            t.draw(g, x + in, y + in);
            t.drawAmount(g, font, x + in, y + in);
            if (catalyst) Plate.catalyst(g, x + in, y + in);
            if (in(mx, my)) g.fillRenderType(net.minecraft.client.renderer.RenderType.guiOverlay(), x + in, y + in, x + in + 16, y + in + 16, 0x50FFF4D0);
        }
    }

    // ---- reading it --------------------------------------------------------------------------------------------

    void draw(GuiGraphics g, Font font, int mx, int my) { marks.forEach(m -> m.draw(g, font, mx, my)); }

    private SlotMark slot(double mx, double my) {
        for (SlotMark s : slots) if (!s.things.isEmpty() && s.in(mx, my)) return s;
        return null;
    }

    Leaf.Spot at(double mx, double my) {
        SlotMark s = slot(mx, my);
        if (s == null) return null;
        Things visible = s.things.displayed();
        return visible.isEmpty() ? null : new Leaf.Spot(visible, visible.shown(), s.x, s.y, s.size(), s.size());
    }

    void tip(GuiGraphics g, Font font, int mx, int my, int x, int y) {
        SlotMark s = slot(mx, my);
        if (s != null) {
            ThingTips.draw(g, font, s.things.displayed(), s.catalyst, s.notes, x, y);
            return;
        }
        for (int i = notes.size() - 1; i >= 0; i--) {
            if (!notes.get(i).in(mx, my)) continue;
            g.renderComponentTooltip(font, notes.get(i).lines(), x, y);
            return;
        }
    }
}
