package com.cybersicilian.exile_core.cue.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * A letter or note in the player's hands, Skyrim's way (#2272): one sheet, folded in thirds, opens as you look at it.
 * The outer flap swings up from the middle third, the inner one down a beat after, each foreshortened as it turns and
 * showing the paper's back while it still lies over the middle; then the ink comes up and the creases stay. The words
 * arrive already read in the tongue they are written in ({@code TongueText}). A long letter scrolls; Esc, the inventory
 * key or a click off the sheet puts it away.
 */
public class LetterScreen extends Screen {
    private static final int PAPER = 0xFFE9DDBA;
    private static final int PAPER_BACK = 0xFFD9C9A0;
    private static final int EDGE = 0xFFA8946A;
    private static final int CREASE = 0x38583C1C;
    private static final int INK = 0x2A1A0C;
    private static final long UNFOLD_MS = 520;
    private static final long STAGGER_MS = 140;
    private static final long INK_MS = 260;
    private static final int WIDTH = 210;
    private static final int MARGIN = 16;
    private static final int LINE = 10;
    private static final int MIN_HEIGHT = 96;

    private final List<Component> lines;
    private List<FormattedCharSequence> rows = List.of();
    private long opened;
    private int scroll;

    public LetterScreen(List<Component> lines) {
        super(Component.empty());
        this.lines = List.copyOf(lines);
    }

    @Override
    protected void init() {
        List<FormattedCharSequence> out = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.add(FormattedCharSequence.EMPTY); // a paragraph's gap
            }
            out.addAll(font.split(lines.get(i), WIDTH - 2 * MARGIN));
        }
        rows = out;
        if (opened == 0) {
            opened = Util.getMillis();
        }
    }

    /** The open sheet's height: the writing and its margins, in whole thirds, within the screen. */
    private int sheetHeight() {
        int h = Mth.clamp(rows.size() * LINE + 2 * MARGIN, MIN_HEIGHT, height - 24);
        return h - h % 3;
    }

    private int shown() {
        return Math.max(1, (sheetHeight() - 2 * MARGIN) / LINE);
    }

    private static float ease(long t) {
        float p = Mth.clamp(t / (float) UNFOLD_MS, 0f, 1f);
        return 1f - (1f - p) * (1f - p) * (1f - p);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        long t = Util.getMillis() - opened;
        int h = sheetHeight();
        int third = h / 3;
        int x0 = (width - WIDTH) / 2;
        int x1 = x0 + WIDTH;
        int m0 = (height - h) / 2 + third; // the middle third, which never moves
        int m1 = m0 + third;
        float outer = Mth.cos((float) Math.PI * (1f - ease(t))) * third;              // -third folded .. +third open
        float inner = Mth.cos((float) Math.PI * (1f - ease(t - STAGGER_MS))) * third;
        int top = Math.round(Math.min(m0, m0 - outer));
        int bottom = Math.round(Math.max(m1, m1 + inner));
        g.fill(x0 + 3, top + 3, x1 + 3, bottom + 3, 0x50000000); // its shadow on whatever is behind
        g.fill(x0, m0, x1, m1, PAPER);
        flap(g, x0, x1, m1, inner, third, true);
        flap(g, x0, x1, m0, outer, third, false);
        g.renderOutline(x0, top, WIDTH, bottom - top, EDGE);
        if (outer >= third - 0.5f && inner >= third - 0.5f) {
            g.hLine(x0 + 2, x1 - 3, m0, CREASE);
            g.hLine(x0 + 2, x1 - 3, m1, CREASE);
            ink(g, x0, top, h, t - UNFOLD_MS - STAGGER_MS);
        }
    }

    /**
     * One flap, hinged on {@code hinge}: {@code reach} past it when open (up for the outer flap, down for the inner),
     * or lying back over the middle third, the paper's back showing, while {@code reach} is negative. Darker as it
     * turns edge-on.
     */
    private static void flap(GuiGraphics g, int x0, int x1, int hinge, float reach, int third, boolean down) {
        int r = Math.round(reach);
        if (r == 0) {
            return;
        }
        float lit = 0.72f + 0.28f * Math.min(1f, Math.abs(reach) / third); // edge-on is darkest
        int colour = shade(r > 0 ? PAPER : PAPER_BACK, lit);
        int dir = down ? 1 : -1;
        int a = hinge;
        int b = hinge + dir * r;
        g.fill(x0, Math.min(a, b), x1, Math.max(a, b), colour);
    }

    private static int shade(int argb, float f) {
        int r = Math.round(((argb >> 16) & 0xFF) * f);
        int gr = Math.round(((argb >> 8) & 0xFF) * f);
        int b = Math.round((argb & 0xFF) * f);
        return (argb & 0xFF000000) | (r << 16) | (gr << 8) | b;
    }

    /** The writing, coming up out of the paper over {@link #INK_MS}; clipped to the sheet, from the scrolled row. */
    private void ink(GuiGraphics g, int x0, int y0, int h, long since) {
        int alpha = Mth.clamp(Math.round(255f * since / INK_MS), 0, 255);
        if (alpha < 8) {
            return;
        }
        int colour = (alpha << 24) | INK;
        g.enableScissor(x0, y0 + MARGIN / 2, x0 + WIDTH, y0 + h - MARGIN / 2);
        int y = y0 + MARGIN;
        for (int i = scroll; i < rows.size() && i < scroll + shown(); i++) {
            g.drawString(font, rows.get(i), x0 + MARGIN, y, colour, false);
            y += LINE;
        }
        g.disableScissor();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, rows.size() - shown()));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int h = sheetHeight();
        int x0 = (width - WIDTH) / 2;
        int y0 = (height - h) / 2;
        if (mouseX < x0 || mouseX > x0 + WIDTH || mouseY < y0 || mouseY > y0 + h) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
