package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.LookKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The Look page of the creation sheet (docs/characters.md): wear the account's own skin, or build a look from the kit:
 * body, skin tone and eyes from the species' palette, hair and its colour, and clothes. Colours are swatches, styles
 * step with arrows, and every change shows on the figure at once. The hovered choice is named in {@link #hovered}.
 */
final class LookPage {
    private static final int ROW = 16, SWATCH = 10, GAP = 3;
    private static final Random RNG = new Random();
    private final Draft draft;
    private int x, y, w, h;
    /** What a click at a place does this frame: [x0, y0, x1, y1] and the action. */
    private final List<Hit> hits = new ArrayList<>();
    /** The choice under the pointer, named, or null. */
    Component hovered;

    private record Hit(int x0, int y0, int x1, int y1, Component name, Runnable act) {
        boolean over(double mx, double my) { return mx >= x0 && mx < x1 && my >= y0 && my < y1; }
    }

    LookPage(Draft draft) { this.draft = draft; }

    void place(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    void render(GuiGraphics g, Font font, int mx, int my) {
        hits.clear();
        hovered = null;
        Appearance a = draft.look;
        LookKit kit = Draft.kit();
        int labelW = Math.min(64, w / 3), vx = x + labelW, vw = w - labelW, yy = y;
        boolean canBuild = kit.dresses(draft.speciesId());

        label(g, font, "skin", x, yy);
        int bx = vx;
        bx = toggle(g, font, tr("built"), !a.own(), canBuild, bx, yy, mx, my, () -> draft.look(built(kit)));
        toggle(g, font, tr("own"), a.own(), true, bx + 4, yy, mx, my, () -> draft.look(a.withOwn(true)));
        yy += ROW + 2;
        if (!canBuild) {
            for (var line : font.split(tr("none_loaded"), w)) {
                g.drawString(font, line, x, yy, FADED, false);
                yy += 10;
            }
            return;
        }
        if (a.own()) {
            for (var line : font.split(tr("own_text"), w)) {
                g.drawString(font, line, x, yy, FADED, false);
                yy += 10;
            }
            return;
        }
        LookKit.Tone tone = kit.tone(a.tone()).orElse(kit.tones(draft.speciesId()).get(0));

        label(g, font, "body", x, yy);
        stepper(g, font, tr(a.slender() ? "slender" : "broad"), vx, vw, yy, mx, my,
                () -> draft.look(a.withSlender(!a.slender())), () -> draft.look(a.withSlender(!a.slender())));
        yy += ROW;

        label(g, font, "tone", x, yy);
        yy = swatches(g, kit.tones(draft.speciesId()), LookKit.Tone::id, LookKit.Tone::name, LookKit.Tone::swatch,
                a.tone(), vx, vw, yy, mx, my, t -> draft.look(a.withTone(t).withEyes(eyesFor(kit, t, a.eyes()))));

        label(g, font, "eyes", x, yy);
        yy = swatches(g, kit.eyes(tone), LookKit.Swatch::id, LookKit.Swatch::name, LookKit.Swatch::rgb, a.eyes(), vx, vw,
                yy, mx, my, e -> draft.look(a.withEyes(e)));

        label(g, font, "hair", x, yy);
        List<String> hairIds = new ArrayList<>();
        hairIds.add("");
        kit.hair().forEach(p -> hairIds.add(p.id()));
        Component hairName = kit.hair(a.hair()).<Component>map(p -> Component.literal(p.name())).orElse(tr("hair_none"));
        stepper(g, font, hairName, vx, vw, yy, mx, my, () -> draft.look(a.withHair(step(hairIds, a.hair(), -1))),
                () -> draft.look(a.withHair(step(hairIds, a.hair(), 1))));
        yy += ROW;

        if (!a.hair().isEmpty()) {
            label(g, font, "hair_colour", x, yy);
            yy = swatches(g, kit.hairColours(), LookKit.Swatch::id, LookKit.Swatch::name, c -> asWorn(c.rgb()),
                    a.hairColour(), vx, vw, yy, mx, my, c -> draft.look(a.withHairColour(c)));
        }

        label(g, font, "outfit", x, yy);
        List<String> outfitIds = kit.outfits().stream().map(LookKit.Part::id).toList();
        Component outfitName = kit.outfit(a.outfit()).<Component>map(p -> Component.literal(p.name())).orElse(tr("hair_none"));
        stepper(g, font, outfitName, vx, vw, yy, mx, my, () -> draft.look(a.withOutfit(step(outfitIds, a.outfit(), -1))),
                () -> draft.look(a.withOutfit(step(outfitIds, a.outfit(), 1))));
        yy += ROW + 4;

        toggle(g, font, tr("roll"), false, true, vx, yy, mx, my, draft::rollLook);
    }

    /** A built look to switch to from the own skin: the one last built, fitted to the species, else a rolled one. */
    private Appearance built(LookKit kit) {
        Appearance back = draft.look.withOwn(false);
        return back.tone().isEmpty() ? kit.roll(draft.speciesId(), RNG) : kit.fit(back, draft.speciesId(), RNG);
    }

    private static String eyesFor(LookKit kit, String toneId, String eyes) {
        return kit.tone(toneId).map(t -> t.eyes().contains(eyes) || t.eyes().isEmpty() ? eyes : t.eyes().get(0)).orElse(eyes);
    }

    /** A hair colour as it shows on the hair: the tint over the grey hair's middle shade (0x94), as the baker paints it. */
    private static int asWorn(int tint) {
        int r = (tint >> 16 & 0xFF) * 0x94 / 255, g = (tint >> 8 & 0xFF) * 0x94 / 255, b = (tint & 0xFF) * 0x94 / 255;
        return r << 16 | g << 8 | b;
    }

    private static String step(List<String> ids, String current, int by) {
        if (ids.isEmpty()) return current;
        int i = Math.max(0, ids.indexOf(current));
        return ids.get(Math.floorMod(i + by, ids.size()));
    }

    private static Component tr(String key) { return Component.translatable("exile_core.creation.look." + key); }

    private static void label(GuiGraphics g, Font font, String key, int x, int y) {
        g.drawString(font, tr(key), x, y + 4, INK, false);
    }

    /** A word that is on or off, ruled like the Ledger's tabs; returns the x after it. */
    private int toggle(GuiGraphics g, Font font, Component text, boolean on, boolean can, int x0, int y0, int mx, int my,
                       Runnable act) {
        int x1 = x0 + font.width(text) + 8, y1 = y0 + ROW - 2;
        boolean over = can && mx >= x0 && mx < x1 && my >= y0 && my < y1;
        g.fill(x0, y0, x1, y1, PAPER_EDGE);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, on || over ? PAPER_SHADE : PAPER);
        if (on) g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, GOLD);
        g.drawString(font, text, x0 + 4, y0 + 4, can ? INK : FADED, false);
        if (can) hits.add(new Hit(x0, y0, x1, y1, text, act));
        return x1;
    }

    /** ◀ value ▶ across the value column. */
    private void stepper(GuiGraphics g, Font font, Component value, int vx, int vw, int y0, int mx, int my,
                         Runnable back, Runnable on) {
        int x1 = vx + vw;
        arrow(g, font, "◀", vx, y0, mx, my, value, back);
        arrow(g, font, "▶", x1 - 12, y0, mx, my, value, on);
        String text = font.plainSubstrByWidth(value.getString(), vw - 28);
        g.drawString(font, text, vx + (vw - font.width(text)) / 2, y0 + 4, INK, false);
    }

    private void arrow(GuiGraphics g, Font font, String glyph, int ax, int y0, int mx, int my, Component name, Runnable act) {
        boolean over = mx >= ax && mx < ax + 12 && my >= y0 && my < y0 + ROW - 2;
        if (over) g.fill(ax, y0, ax + 12, y0 + ROW - 2, PAPER_SHADE);
        g.drawString(font, glyph, ax + 2, y0 + 4, over ? GOLD : INK, false);
        hits.add(new Hit(ax, y0, ax + 12, y0 + ROW - 2, name, act));
    }

    /** A row of colour swatches that wraps; the picked one is ringed in gold. Returns the y under it. */
    private <T> int swatches(GuiGraphics g, List<T> items, Function<T, String> id, Function<T, String> name,
                             ToIntFunction<T> rgb, String picked, int vx, int vw, int y0, int mx, int my,
                             Consumer<String> pick) {
        int perRow = Math.max(1, (vw + GAP) / (SWATCH + GAP)), rows = (items.size() + perRow - 1) / perRow;
        for (int i = 0; i < items.size(); i++) {
            T t = items.get(i);
            int sx = vx + (i % perRow) * (SWATCH + GAP), sy = y0 + 3 + (i / perRow) * (SWATCH + GAP);
            boolean on = id.apply(t).equals(picked), over = mx >= sx && mx < sx + SWATCH && my >= sy && my < sy + SWATCH;
            g.fill(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, on ? GOLD : over ? INK : PAPER_EDGE);
            g.fill(sx, sy, sx + SWATCH, sy + SWATCH, 0xFF000000 | rgb.applyAsInt(t));
            String value = id.apply(t);
            hits.add(new Hit(sx, sy, sx + SWATCH, sy + SWATCH, Component.literal(name.apply(t)), () -> pick.accept(value)));
        }
        return y0 + Math.max(ROW, 6 + rows * (SWATCH + GAP));
    }

    /** Names the choice under the pointer for the sheet's foot; call after render. */
    void hover(double mx, double my) {
        for (Hit hit : hits) if (hit.over(mx, my)) hovered = hit.name();
    }

    boolean mouseClicked(double mx, double my) {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false;
        for (Hit hit : hits) {
            if (hit.over(mx, my)) {
                hit.act().run();
                return true;
            }
        }
        return false;
    }
}
