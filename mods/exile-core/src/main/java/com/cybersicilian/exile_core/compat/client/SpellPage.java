package com.cybersicilian.exile_core.compat.client;

import static com.cybersicilian.exile_core.compat.client.SpellPageLayout.*;
import static com.cybersicilian.exile_core.compat.client.SpellReading.label;

import com.cybersicilian.exile_core.compat.client.SpellReading.Role;
import com.cybersicilian.exile_core.compat.client.SpellReading.Step;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Read the chain down the free leaf of an Ars book. A full spread keeps its glyph buttons and gets a narrow heading. */
public final class SpellPage {
    private static final int INK = 0xFF392539, SECONDARY = 0xFF604C37, GOLD = 0xFFC19C54, WARNING = 0xFF9B2C24;
    private static final int PAPER = 0xFFFFF5DA;
    private static final int FORM = 0xFF77398C, EFFECT = 0xFF116863, AUGMENT = 0xFF90500D, FILTER = 0xFF38578A;

    private SpellPage() {}

    public static void draw(GuiGraphics g, Screen screen, SpellReading reading, List<?> cells, int offset,
                            int mouseX, int mouseY) {
        var layout = SpellPageLayout.centered(screen.width, screen.height);
        int x = PAGE_X, y = PAGE_Y;
        Font font = Minecraft.getInstance().font;
        int hover = layout.stepAt(mouseX, mouseY, offset, cells);
        if (occupied(screen, layout)) {
            heading(g, font, layout.stripY(), reading, hover);
            return;
        }
        if (reading.steps().isEmpty()) {
            firstSpell(g, font, x, y);
            return;
        }
        String title = label("order"), circle = label("circle", reading.circle());
        text(g, font, title, x, y, WIDTH - font.width(circle) - 3, INK);
        g.drawString(font, circle, x + WIDTH - font.width(circle), y, FORM, false);
        g.fill(x, y + 11, x + WIDTH, y + 12, GOLD);
        var steps = reading.steps();
        int count = steps.size();
        int pitch = count <= 3 ? 25 : count <= 5 ? 16 : 10;
        int focus = focus(reading, hover);
        int first = start(count, 8, focus);
        int shown = Math.min(count, 8);
        int top = y + 15 + (count == 2 ? 6 : 0);
        for (int i = first; i < first + shown; i++) {
            int row = top + (i - first) * pitch;
            Step step = steps.get(i);
            int inset = step.parent() >= 0 ? 8 : 0;
            int tone = reading.problem() == i ? WARNING : ink(step.role());
            if (i > first && pitch >= 16) {
                int last = steps.get(i - 1).parent() >= 0 ? 8 : 0;
                g.fill(x + last + 10, row - 4, x + last + 12, row, tone);
                g.fill(x + last + 10, row - 3, x + inset + 12, row - 2, tone);
            }
            if (pitch == 25) {
                block(g, font, x + inset, row, WIDTH - inset, step, tone, i == hover, i == reading.problem());
            } else {
                shortLine(g, font, x + inset, row, WIDTH - inset, step, i + 1, pitch, tone, i == hover);
            }
        }
        String hint = reading.hint();
        if (reading.problem() < 0) {
            if (count > shown) hint = (first + 1) + "–" + (first + shown) + " / " + count;
            if (focus >= 0) hint = count > 3 ? steps.get(focus).action() : label("click");
        }
        int help = reading.problem() >= 0 ? WARNING : SECONDARY;
        if (count == 1 && hover < 0 && reading.problem() < 0 &&
                steps.getFirst().glyph().is(MethodProjectile.INSTANCE.getGlyph())) {
            // Keep the suggested icon in place until the first hit has an effect. Never suggest Harm on Self.
            suggestHarm(g, font, x, y);
        } else if (count <= 3) {
            int line = y + (count == 1 ? 57 : count == 2 ? 80 : 90);
            wrapped(g, font, hint, x, line, WIDTH, 2, help);
        } else {
            text(g, font, hint, x, y + 96, WIDTH, help);
        }
        g.fill(x, y + 108, x + WIDTH, y + 109, GOLD);
        int bottom = y + 113;
        gem(g, x + 4, bottom + 3, FORM);
        text(g, font, reading.costText(), x + 13, bottom, WIDTH - 14, FORM);
    }

    /** Test actual widgets, including a partial final row and add-on buttons. Never draw over a clickable glyph. */
    private static boolean occupied(Screen screen, SpellPageLayout layout) {
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget w && w.visible
                    && layout.occupiedBy(w.getX(), w.getY(), w.getWidth(), w.getHeight())) return true;
        }
        return false;
    }

    private static int focus(SpellReading r, int hover) {
        return hover >= 0 && hover < r.steps().size() ? hover : r.problem();
    }

    private static int ink(Role role) {
        return switch (role) {
            case FORM -> FORM;
            case EFFECT -> EFFECT;
            case AUGMENT -> AUGMENT;
            case FILTER -> FILTER;
        };
    }

    private static void firstSpell(GuiGraphics g, Font f, int x, int y) {
        text(g, f, label("start"), x, y, WIDTH, INK);
        g.fill(x, y + 11, x + WIDTH, y + 12, GOLD);
        var projectile = MethodProjectile.INSTANCE;
        starter(g, f, x, y + 19, FORM, label("pick_form"), projectile.getLocaleName(), projectile.getGlyph().getDefaultInstance());
        suggestHarm(g, f, x, y);
        g.fill(x, y + 87, x + WIDTH, y + 88, GOLD);
        wrapped(g, f, label("start_help"), x, y + 93, WIDTH, 3, SECONDARY);
    }

    private static void suggestHarm(GuiGraphics g, Font f, int x, int y) {
        var harm = EffectHarm.INSTANCE;
        starter(g, f, x, y + 55, EFFECT, label("pick_effect"), harm.getLocaleName(), harm.getGlyph().getDefaultInstance());
    }

    private static void starter(GuiGraphics g, Font f, int x, int y, int tone, String title, String name, ItemStack glyph) {
        g.renderItem(glyph, x + 1, y + 3);
        text(g, f, title, x + 22, y, WIDTH - 22, tone);
        text(g, f, label("try", name), x + 22, y + 12, WIDTH - 22, INK);
    }

    private static void block(GuiGraphics g, Font f, int x, int y, int w, Step step, int ink, boolean lit, boolean problem) {
        String name = step.name();
        String role = label(step.role().name().toLowerCase(Locale.ROOT));
        int wash = (lit ? 0x43000000 : 0x1C000000) | (ink & 0xFFFFFF);
        g.fill(x + 1, y, x + w - 1, y + 23, wash);
        g.fill(x, y + 1, x + 2, y + 22, ink);
        g.fill(x + 2, y + 22, x + w - 1, y + 23, wash);
        g.renderItem(step.glyph(), x + 4, y + 3);
        text(g, f, name, x + 23, y + 2, w - 25, ink);
        if (f.width(name) + f.width(role) + 31 <= w)
            g.drawString(f, role, x + w - 3 - f.width(role), y + 2, SECONDARY, false);
        text(g, f, problem ? label("misplaced") : step.action(), x + 23, y + 13, w - 25, INK);
    }

    private static void shortLine(GuiGraphics g, Font f, int x, int y, int w, Step step, int index, int pitch,
                                  int ink, boolean lit) {
        if (lit) g.fill(x, y, x + w, y + pitch - 1, 0x37BF842D);
        if (pitch == 16) {
            g.renderItem(step.glyph(), x + 2, y - 1);
            text(g, f, (ink == WARNING ? "! " : "") + step.name(), x + 21, y + 3, w - 21, ink);
        } else {
            text(g, f, index + (ink == WARNING ? "! " : "  ") + step.name(), x + 1, y, w - 1, ink);
        }
    }

    /** A full glyph catalogue may use both leaves. Keep the sequence in the margin above the native search field. */
    private static void heading(GuiGraphics g, Font f, int y, SpellReading r, int hover) {
        int x = STRIP_X, w = STRIP_WIDTH;
        g.fill(x, y, x + w, y + STRIP_HEIGHT, 0xFC52392E);
        g.fill(x + 1, y + 1, x + w - 1, y + STRIP_HEIGHT - 1, PAPER);
        if (r.steps().isEmpty()) {
            text(g, f, label("start"), x + 4, y + 2, w - 8, INK);
            text(g, f, r.hint(), x + 4, y + 11, w - 8, SECONDARY);
            return;
        }
        String cost = r.costText();
        String circle = label("circle", r.circle());
        int right = x + w - 4;
        g.drawString(f, cost, right - f.width(cost), y + 2, FORM, false);
        g.drawString(f, circle, right - f.width(circle), y + 11, FORM, false);
        int limit = w - 16 - Math.max(f.width(cost), f.width(circle));
        int focus = focus(r, hover);
        String chain = chain(f, r.steps(), focus, limit);
        text(g, f, chain, x + 4, y + 2, limit, INK);
        String hint = r.hint();
        if (r.problem() < 0 && focus >= 0) hint = r.steps().get(focus).action();
        text(g, f, hint, x + 4, y + 11, limit, r.problem() < 0 ? SECONDARY : WARNING);
    }

    private static String chain(Font f, List<Step> steps, int focus, int width) {
        int at = focus < 0 ? steps.size() - 1 : focus;
        String result = steps.get(at).name();
        int start = at, end = at;
        while (start > 0 && f.width(result) + f.width(steps.get(start - 1).name()) + 27 < width)
            result = steps.get(--start).name() + " → " + result;
        while (end + 1 < steps.size() && f.width(result) + f.width(steps.get(end + 1).name()) + 27 < width)
            result = result + " → " + steps.get(++end).name();
        return (start > 0 ? "… " : "") + result + (end + 1 < steps.size() ? " …" : "");
    }

    private static void gem(GuiGraphics g, int x, int y, int ink) {
        for (int i = -4; i <= 4; i++) {
            int half = 4 - Math.abs(i);
            g.fill(x - half, y + i, x + half + 1, y + i + 1, ink);
        }
        g.fill(x - 1, y - 2, x + 1, y, PAPER);
    }

    private static void text(GuiGraphics g, Font f, String s, int x, int y, int max, int ink) {
        if (max < f.width("…")) return;
        if (f.width(s) > max) s = f.plainSubstrByWidth(s, max - f.width("…")) + "…";
        g.drawString(f, s, x, y, ink, false);
    }

    private static void wrapped(GuiGraphics g, Font f, String s, int x, int y, int width, int lines, int ink) {
        int drawn = 0;
        for (var line : f.split(Component.literal(s), width)) {
            if (drawn >= lines) return;
            g.drawString(f, line, x, y + drawn * 10, ink, false);
            drawn++;
        }
    }
}
