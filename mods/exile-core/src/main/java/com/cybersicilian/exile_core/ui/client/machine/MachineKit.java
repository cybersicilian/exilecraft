package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The machine panel's pieces, drawn on {@link DuskArt} (#2552): the state mark, a buffer slot with its fill, a
 * one-click chip, the why-mark, grade diamonds and the Record sparkline. Every machine's panel is put together from
 * these, so they all read alike (docs/feedback.md § Icons before words: icons and figures, words on hover).
 */
public final class MachineKit {
    public static final int SLOT = 18, CHIP_H = 18;

    private MachineKit() {}

    /** A state's colour: green working, red starved, amber blocked, ember hot, muted idle. */
    public static int colour(MachinePanel.Kind kind) {
        return switch (kind) {
            case WORKING -> Dusk.STAMINA;
            case STARVED -> Dusk.HEALTH;
            case BLOCKED -> Dusk.CALORIES;
            case HOT -> 0xE0703A;
            case IDLE -> Dusk.MUTED;
        };
    }

    /** The big state mark: a diamond in the state's colour with a dark heart, centred on (cx, cy). */
    public static void stateMark(GuiGraphics g, int cx, int cy, MachinePanel.Kind kind) {
        DuskArt.diamond(g, cx, cy, 8, DuskArt.opaque(Dusk.EDGE));
        DuskArt.diamond(g, cx, cy, 7, DuskArt.opaque(colour(kind)));
        DuskArt.diamond(g, cx, cy, 3, DuskArt.shade(colour(kind), 0.45f, 0));
        if (kind == MachinePanel.Kind.WORKING) DuskArt.diamond(g, cx, cy, 1, DuskArt.opaque(Dusk.GILT_HI));
    }

    /** The why-mark: a small gilt-edged box with a "?", lit under the mouse. */
    public static void whyMark(GuiGraphics g, Font font, int x, int y, boolean lit) {
        g.fill(x, y, x + 11, y + 11, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : Dusk.BUTTON));
        DuskArt.box(g, x, y, 11, 11, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.GILT_DIM));
        g.drawString(font, "?", x + 3, y + 2, DuskArt.opaque(Dusk.HEADING), false);
    }

    /** A slot holding {@code stack}, a fill bar along its foot in {@code tint} (none when fill is 0), a lock mark. */
    public static void slot(GuiGraphics g, Font font, int x, int y, ItemStack stack, float fill, int tint, boolean locked, boolean current) {
        DuskArt.slot(g, x, y, SLOT, SLOT);
        if (current) DuskArt.box(g, x, y, SLOT, SLOT, DuskArt.opaque(Dusk.GILT));
        if (!stack.isEmpty()) {
            g.renderItem(stack, x + 1, y + 1);
            g.renderItemDecorations(font, stack, x + 1, y + 1);
        }
        if (fill > 0f) DuskArt.barFill(g, x + 1, y + SLOT - 3, SLOT - 2, 2, fill, tint & 0xFFFFFF, false);
        if (locked) DuskArt.diamond(g, x + SLOT - 3, y + 2, 1, DuskArt.opaque(Dusk.GILT_HI));
    }

    /** An empty slot showing where something could go: a dim "+". */
    public static void ghostSlot(GuiGraphics g, Font font, int x, int y, boolean lit) {
        DuskArt.slot(g, x, y, SLOT, SLOT);
        if (lit) DuskArt.box(g, x, y, SLOT, SLOT, DuskArt.opaque(Dusk.GILT_DIM));
        g.drawString(font, "+", x + 6, y + 5, DuskArt.opaque(lit ? Dusk.HEADING : Dusk.MARK), false);
    }

    /** The width {@link #chip} takes. */
    public static int chipWidth(Font font, ItemStack icon, Component text) {
        return (icon.isEmpty() ? 4 : 19) + font.width(text) + 5;
    }

    /** A one-click chip: an icon and a short word on a button face; returns its width. */
    public static int chip(GuiGraphics g, Font font, int x, int y, ItemStack icon, Component text, boolean lit) {
        int w = chipWidth(font, icon, text);
        g.fill(x, y, x + w, y + CHIP_H, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : Dusk.BUTTON));
        DuskArt.box(g, x, y, w, CHIP_H, DuskArt.opaque(lit ? Dusk.GILT : Dusk.SLOT_EDGE));
        int tx = x + 4;
        if (!icon.isEmpty()) {
            g.renderItem(icon, x + 1, y + 1);
            tx = x + 19;
        }
        g.drawString(font, text, tx, y + 5, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.TEXT), false);
        return w;
    }

    /** {@code n} gilt diamonds in a row from (x, cy): a core grade. Returns the width. */
    public static int grade(GuiGraphics g, int x, int cy, int n) {
        for (int i = 0; i < n; i++) DuskArt.diamond(g, x + 3 + i * 7, cy, 2, DuskArt.opaque(Dusk.GILT));
        return n * 7;
    }

    /** The Record: one bar per minute, oldest at the left, scaled to the busiest minute. */
    public static void spark(GuiGraphics g, int x, int y, int h, List<Integer> counts) {
        int max = 1;
        for (int c : counts) max = Math.max(max, c);
        g.fill(x - 1, y + h, x + counts.size() * 4, y + h + 1, DuskArt.opaque(Dusk.SLOT_EDGE));
        for (int i = 0; i < counts.size(); i++) {
            int bar = Math.round(h * counts.get(i) / (float) max);
            if (bar == 0 && counts.get(i) > 0) bar = 1;
            boolean now = i == counts.size() - 1;
            g.fill(x + i * 4, y + h - bar, x + i * 4 + 3, y + h, DuskArt.opaque(now ? Dusk.GILT_HI : Dusk.GILT));
        }
    }
}
