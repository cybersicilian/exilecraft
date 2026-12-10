package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A page laid out a piece at a time: each place put down says what it takes, gives or needs. */
public final class LaidPage extends Page {
    private final List<Consumer<PageSheet>> marks = new ArrayList<>();
    private boolean byHand, plans = true;

    public LaidPage(PageKind kind, @Nullable ResourceLocation id, int width, int height) { super(kind, id, width, height); }

    public LaidPage in(Things t, int x, int y) { return place(t, x, y, inputs, false); }

    /** Needed, not used up. */
    public LaidPage keep(Things t, int x, int y) { return place(t, x, y, catalysts, true); }

    /** What is made, in a place of its own. */
    public LaidPage out(Things t, int x, int y) { return place(t, x, y, outputs, false); }

    /** What the page is about, in a 26 x 26 box. */
    public LaidPage outLarge(Things t, int x, int y) {
        outputs.add(t);
        return mark(w -> w.addSlot(t, x, y).large(true));
    }

    /** A picture only. */
    public LaidPage show(Things t, int x, int y) { return mark(w -> w.addSlot(t, x, y).drawBack(false)); }

    private LaidPage place(Things t, int x, int y, List<Things> to, boolean kept) {
        if (!t.isEmpty()) to.add(t);
        return mark(w -> w.addSlot(t, x, y).catalyst(kept));
    }

    public LaidPage plate(Plate p, int x, int y) { return mark(w -> w.addTexture(p, x, y)); }

    /** An arrow that fills over so many ticks. */
    public LaidPage arrow(int x, int y, int ticks) { return mark(w -> w.addFillingArrow(x, y, Math.max(1, ticks) * 50)); }

    public LaidPage flame(int x, int y) { return mark(w -> w.addBurningFlame(x, y, 6000)); }

    /** Ink, wrapped to the page from {@code x}. */
    public LaidPage text(Component words, int x, int y, int colour) { return mark(w -> Paper.inkWrapped(w, words, x, y, width - x, colour)); }

    public LaidPage tip(int x, int y, int w, int h, Component... lines) { return mark(s -> s.addTooltipText(List.of(lines), x, y, w, h)); }

    public LaidPage mark(Consumer<PageSheet> m) {
        marks.add(m);
        return this;
    }

    /** Shows whether or not a place to make it has been met. */
    public LaidPage byHand(boolean on) {
        byHand = on;
        return this;
    }

    /** Nothing the Plan counts with. */
    public LaidPage shownOnly() {
        plans = false;
        return this;
    }

    @Override
    public boolean byHand() { return byHand; }

    @Override
    public boolean plans() { return plans && super.plans(); }

    @Override
    protected void draw(PageSheet w) { marks.forEach(m -> m.accept(w)); }
}
