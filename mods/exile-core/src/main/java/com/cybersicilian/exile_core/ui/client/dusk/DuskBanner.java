package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * A banner across the top of the screen in the dusk look: a dark band that thins out at both ends between two gilt
 * lines, an emblem in a diamond standing on the upper line, a spaced heading, and a line or two under it. The level-up
 * banners and the location banner are both drawn here (Ian, 2026-12-02: "Location banners should look like the level up
 * banners, please. (and maybe we can animate that)"), so they keep one look.
 *
 * <p>It plays in: the band unrolls from the middle, the emblem drops into its diamond, the heading's letters settle in
 * from the middle out, the lines under it follow, and a glint runs out along the gilt to both ends. It narrows and fades
 * as it goes. Banners stack: one higher up says where it ends ({@link #standing}) and the next keeps below it
 * ({@link #below}).
 */
public final class DuskBanner {
    /** Half the narrowest band; how far the emblem's diamond stands above the band. */
    public static final int HALF = 96, CROWN = 10;
    private static final int GAP = 2, MIN_TALL = 34, PAD = 28;
    private static final long FADE_IN_MS = 180, UNROLL_MS = 420, POP_FROM_MS = 80, POP_MS = 320;
    private static final long LETTER_MS = 170, LETTER_STEP_MS = 24, LINES_FROM_MS = 160, LINES_MS = 260;
    private static final long GLINT_FROM_MS = 260, GLINT_MS = 700;
    private static final int GLINT = 0xFFF6DC;
    /** A banner's bottom counts for the ones under it this long, so a banner that stops drawing frees its room. */
    private static final long STANDING_NS = 100_000_000L;

    private static int floor;
    private static long floorAt;

    private DuskBanner() {}

    /** What a banner shows. {@code grand} lights its gilt and heading brighter (a mastered skill, a character level). */
    public record Banner(Emblem emblem, Component heading, List<Line> lines, boolean grand) {}

    /** A line under the heading, in {@code rgb}; small lines are three-quarter size. */
    public record Line(Component text, int rgb, boolean small) {
        public static Line plain(Component text) { return new Line(text, Dusk.TEXT, false); }

        int tall() { return small ? 8 : 10; }
    }

    /** Draws the emblem centred on {@code cx, cy} at {@code alpha} (0 to 255); the banner scales it as it pops in. */
    @FunctionalInterface
    public interface Emblem {
        void draw(GuiGraphics g, int cx, int cy, int alpha);
    }

    /** How tall the band is, from its top line to its bottom one. */
    public static int tall(Banner b) {
        int t = 24;
        for (Line l : b.lines) if (!l.text.getString().isEmpty()) t += l.tall();
        return Math.max(MIN_TALL, t);
    }

    /**
     * Draws {@code b} with its band's top at {@code y} (the emblem stands {@link #CROWN} above it). {@code age} is how
     * long it has shown in milliseconds, {@code textAge} how long its words have (less when they changed while it
     * showed), and {@code out} is 1 while it stays, falling to 0 as it goes. Returns the band's bottom.
     */
    public static int draw(GuiGraphics g, Font font, Banner b, int cx, int y, long age, long textAge, float out) {
        int tall = tall(b);
        float shown = clamp(age / (float) FADE_IN_MS) * clamp(out);
        int a = Math.round(255 * shown);
        if (a <= 4) return y + tall;
        int widest = spacedWidth(font, b.heading.getString());
        for (Line l : b.lines) widest = Math.max(widest, Math.round(font.width(l.text) * (l.small ? 0.75f : 1f)));
        float unroll = easeOut(clamp(age / (float) UNROLL_MS));
        int half = Math.round(Math.max(HALF, widest / 2 + PAD) * unroll * (0.6f + 0.4f * clamp(out)));
        int gilt = b.grand ? Dusk.GILT_HI : Dusk.GILT;
        float glint = (age - GLINT_FROM_MS) / (float) GLINT_MS;
        band(g, cx, y, half, tall, Dusk.PANEL, a * 205 / 255, -1f);
        band(g, cx, y, half, 1, gilt, a, glint);
        band(g, cx, y + tall - 1, half, 1, gilt, a, glint);
        float pop = backOut(clamp((age - POP_FROM_MS) / (float) POP_MS));
        if (pop > 0.02f) {
            g.pose().pushPose();
            g.pose().translate(cx + 0.5f, y + 0.5f, 0);
            g.pose().scale(pop, pop, 1);
            g.pose().translate(-cx - 0.5f, -y - 0.5f, 0);
            b.emblem.draw(g, cx, y, a);
            g.pose().popPose();
        }
        letters(g, font, b.heading.getString(), cx, y + 11, b.grand ? Dusk.GILT_HI : Dusk.HEADING, textAge, shown);
        int la = Math.round(255 * shown * clamp((textAge - LINES_FROM_MS) / (float) LINES_MS));
        int ly = y + 22;
        for (Line l : b.lines) {
            if (l.text.getString().isEmpty()) continue;
            if (la > 4) line(g, font, l, cx, ly, la);
            ly += l.tall();
        }
        return y + tall;
    }

    /** Says a banner reaching down to {@code bottom} is showing this frame, so the banners drawn after it keep below. */
    public static void standing(int bottom) {
        long now = System.nanoTime();
        floor = now - floorAt < STANDING_NS ? Math.max(floor, bottom) : bottom;
        floorAt = now;
    }

    /** Where a banner that would stand at {@code y} must stand so its emblem clears the banners above it. */
    public static int below(int y) {
        return System.nanoTime() - floorAt < STANDING_NS ? Math.max(y, floor + CROWN + 4) : y;
    }

    /** The heading, its letters {@link #GAP} apart, each dropping into place from the middle out. */
    private static void letters(GuiGraphics g, Font font, String text, int cx, int y, int rgb, long age, float alpha) {
        Spaced sp = spaced(font, text);
        int x = cx - sp.width() / 2;
        float mid = (sp.letters().length - 1) / 2f;
        for (int i = 0; i < sp.letters().length; i++) {
            float k = clamp((age - Math.round(Math.abs(i - mid) * LETTER_STEP_MS)) / (float) LETTER_MS);
            int a = Math.round(255 * alpha * k);
            if (a > 4) {
                g.pose().pushPose();
                g.pose().translate(0, -3f * (1f - easeOut(k)), 0);
                g.drawString(font, sp.letters()[i], x, y, DuskArt.argb(rgb, a), true);
                g.pose().popPose();
            }
            x += sp.widths()[i] + GAP;
        }
    }

    private static void line(GuiGraphics g, Font font, Line l, int cx, int y, int alpha) {
        int argb = DuskArt.argb(l.rgb, alpha);
        if (!l.small) {
            g.drawString(font, l.text, cx - font.width(l.text) / 2, y, argb, true);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(font, l.text, -font.width(l.text) / 2, 0, argb, true);
        g.pose().popPose();
    }

    private static int spacedWidth(Font font, String text) {
        return spaced(font, text).width();
    }

    /** A heading split into letters and measured, kept while it shows (#2261: it was split and measured every frame). */
    private record Spaced(String[] letters, int[] widths, int width) {}

    /** Headings showing now (a few banners at most stand at once); cleared when it grows or the font changes. */
    private static final java.util.Map<String, Spaced> SPACED = new java.util.HashMap<>();
    private static Font spacedFont;

    private static Spaced spaced(Font font, String text) {
        if (font != spacedFont || SPACED.size() > 8) {
            SPACED.clear();
            spacedFont = font;
        }
        Spaced known = SPACED.get(text);
        if (known != null) return known;
        int[] points = text.codePoints().toArray();
        String[] letters = new String[points.length];
        int[] widths = new int[points.length];
        int w = -GAP;
        for (int i = 0; i < points.length; i++) {
            letters[i] = Character.toString(points[i]);
            widths[i] = font.width(letters[i]);
            w += widths[i] + GAP;
        }
        Spaced made = new Spaced(letters, widths, Math.max(0, w));
        SPACED.put(text, made);
        return made;
    }

    /**
     * A bar {@code half} pixels each way from {@code cx} that thins out to nothing at both ends. A {@code glint} from 0
     * to 1 is a bright spot run from the middle to the ends; outside that, none.
     */
    private static void band(GuiGraphics g, int cx, int y, int half, int h, int rgb, int alpha, float glint) {
        int step = 4;
        boolean lit = glint >= 0f && glint <= 1.15f;
        float at = glint * half;
        for (int d = 0; d < half; d += step) {
            int c = rgb;
            if (lit) {
                float off = (d - at) / 14f;
                c = mix(rgb, GLINT, (float) Math.exp(-off * off) * (1f - Math.max(0f, glint - 0.85f) / 0.3f));
            }
            int argb = DuskArt.argb(c, Math.round(alpha * Math.min(1f, 1.6f * (1f - d / (float) half))));
            g.fill(cx + d, y, cx + d + step, y + h, argb);
            g.fill(cx - d - step, y, cx - d, y + h, argb);
        }
    }

    private static int mix(int from, int to, float t) {
        t = clamp(t);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
        int gr = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
        int bl = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return r << 16 | gr << 8 | bl;
    }

    private static float clamp(float t) { return Mth.clamp(t, 0f, 1f); }

    private static float easeOut(float t) { return 1f - (1f - t) * (1f - t) * (1f - t); }

    /** Overshoots a little past 1 and settles back, for the emblem dropping in. */
    private static float backOut(float t) {
        float s = 1.7f, u = t - 1f;
        return t <= 0f ? 0f : 1f + (s + 1f) * u * u * u + s * u * u;
    }
}
