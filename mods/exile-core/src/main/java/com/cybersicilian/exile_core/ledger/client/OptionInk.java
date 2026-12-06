package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * Any vanilla (or modded) {@link OptionInstance} written as a line of ink on a Ledger page: a toggle is a box ticked
 * in ink, a choice is a word you click through (right-click goes back), a slider is a ruled line with a brass bead you
 * drag. Each option keeps its own button, never drawn, which holds the value logic the game gives it (cycling, sliders
 * that apply on release, saving options.txt, callbacks such as fullscreen), so every option behaves exactly as on the
 * vanilla screens. Reusable by any page or device that sets options.
 */
final class OptionInk {
    static final int LINE = 11, SLIDER = 17;
    private static final Field SLIDER_VALUE = field(AbstractSliderButton.class, "value");
    private static final Field TOOLTIP_TEXT = field(Tooltip.class, "message");

    /** Where an option sits on the page this frame; the page's click and drag land on these. */
    record Spot(int x, int y, int w, int h, AbstractWidget widget, OptionInstance<?> option) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Map<OptionInstance<?>, AbstractWidget> widgets = new IdentityHashMap<>();
    final List<Spot> spots = new ArrayList<>();
    private AbstractWidget dragging;

    /** Forgets the buttons, so each is made again from the option's current value (after a page turn or a profile). */
    void reset() {
        widgets.clear();
        dragging = null;
    }

    AbstractWidget widget(OptionInstance<?> o) {
        return widgets.computeIfAbsent(o, k -> k.createButton(Minecraft.getInstance().options, 0, 0, 100));
    }

    int height(OptionInstance<?> o) { return widget(o) instanceof AbstractSliderButton ? SLIDER : LINE; }

    /** Writes the option at ({@code x}, {@code y}) across {@code w}; returns the y under it. */
    int draw(LedgerCtx c, OptionInstance<?> o, int x, int y, int w) { return draw(c, o, x, y, w, true); }

    /** As {@link #draw(LedgerCtx, OptionInstance, int, int, int)}; a disabled option is written faded and takes no click. */
    int draw(LedgerCtx c, OptionInstance<?> o, int x, int y, int w, boolean enabled) {
        AbstractWidget wd = widget(o);
        GuiGraphics g = c.g();
        Font font = c.font();
        String caption = o.toString();
        boolean hover = enabled && c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y - 1 && c.mouseY() < y + height(o) - 1;
        int ink = enabled ? INK : FADED, red = enabled ? RED_INK : FADED;
        int spotsBefore = spots.size();
        List<Component> tip = tip(wd);
        if (wd instanceof AbstractSliderButton) {
            String value = value(wd, caption);
            c.text(Component.literal(font.plainSubstrByWidth(caption, w - font.width(value) - 4)), x, y, ink);
            c.right(value, x + w, y, hover ? GOLD : FADED);
            int ry = y + 11;
            g.fill(x, ry, x + w, ry + 1, PAPER_EDGE);   // the rule
            for (int i = 0; i <= 4; i++) g.fill(x + i * (w - 1) / 4, ry - 1, x + i * (w - 1) / 4 + 1, ry + 2, PAPER_EDGE);
            int bx = x + (int) Math.round(fraction(wd) * (w - 5));
            g.fill(bx, ry - 2, bx + 5, ry + 3, LedgerScreen.BRASS_DARK);   // the bead
            g.fill(bx + 1, ry - 1, bx + 4, ry + 2, hover || wd == dragging ? 0xFFE8C860 : LedgerScreen.BRASS);
            wd.setX(x);
            wd.setY(ry - 3);
            wd.setWidth(w);
            wd.setHeight(8);
            spots.add(new Spot(x, ry - 4, w, 9, wd, o));
        } else if (o.get() instanceof Boolean on) {
            c.text(Component.literal(font.plainSubstrByWidth(caption, w - 12)), x, y, ink);
            int bx = x + w - 8;
            g.fill(bx, y, bx + 7, y + 7, hover ? GOLD : ink);
            g.fill(bx + 1, y + 1, bx + 6, y + 6, LedgerScreen.PAPER);
            if (on) for (int i = 0; i < 5; i++) {   // a pen tick
                int ty = i < 2 ? y + 3 + i : y + 4 - (i - 2) * 2;
                g.fill(bx + 1 + i, ty, bx + 2 + i, ty + 2, red);
            }
            spots.add(new Spot(x, y - 1, w, LINE, wd, o));
        } else {
            String value = value(wd, caption);
            int vw = Math.min(font.width(value), w / 2);
            c.text(Component.literal(font.plainSubstrByWidth(caption, w - vw - 4)), x, y, ink);
            c.right(font.plainSubstrByWidth(value, vw), x + w, y, hover ? GOLD : red);
            if (hover) g.fill(x + w - vw, y + 8, x + w, y + 9, GOLD);
            spots.add(new Spot(x, y - 1, w, LINE, wd, o));
        }
        if (!enabled) while (spots.size() > spotsBefore) spots.remove(spots.size() - 1);   // written, not set
        c.hot().add(x, y - 1, w, height(o) - 1, null, tip);
        return y + height(o);
    }

    /** A click on the page: true when it landed on an option. */
    boolean click(double mx, double my, int button) {
        for (Spot s : spots) {
            if (!s.in(mx, my)) continue;
            if (s.widget instanceof AbstractSliderButton sl) {
                if (button == 0 && sl.mouseClicked(mx, Math.max(sl.getY(), Math.min(my, sl.getY() + 7)), 0)) dragging = sl;
            } else if (s.widget instanceof CycleButton<?> cy) {
                if (button == 1) cy.mouseScrolled(mx, my, 0, 1);   // back one
                else cy.onPress();
                after(s.option);
            }
            return true;
        }
        return false;
    }

    boolean drag(double mx, double my, double dx, double dy) {
        if (dragging == null) return false;
        dragging.mouseDragged(mx, my, 0, dx, dy);
        return true;
    }

    boolean release(double mx, double my) {
        if (dragging == null) return false;
        dragging.mouseReleased(mx, my, 0);
        if (dragging instanceof OptionInstance.OptionInstanceSliderButton<?> s) s.applyUnsavedValue();   // no 600 ms wait unseen
        dragging = null;
        return true;
    }

    /** What the vanilla screens do around an option besides setting it. */
    private void after(OptionInstance<?> o) {
        Minecraft mc = Minecraft.getInstance();
        if (o == mc.options.guiScale()) mc.resizeDisplay();
    }

    /** The value part of the button's "Caption: value" message. */
    private static String value(AbstractWidget w, String caption) {
        String m = w.getMessage().getString();
        return m.startsWith(caption + ": ") ? m.substring(caption.length() + 2) : m;
    }

    private static double fraction(AbstractWidget w) {
        try {
            return SLIDER_VALUE == null ? 0.5 : SLIDER_VALUE.getDouble(w);
        } catch (IllegalAccessException e) {
            return 0.5;
        }
    }

    private static List<Component> tip(AbstractWidget w) {
        Tooltip t = w.getTooltip();
        if (t == null || TOOLTIP_TEXT == null) return null;
        try {
            return TOOLTIP_TEXT.get(t) instanceof Component c ? List.of(c) : null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            return ObfuscationReflectionHelper.findField(owner, name);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
