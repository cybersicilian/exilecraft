package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.house.RoomCard;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The folded card's facts as a flow of chips (icon, then its figures) that wraps onto as many lines as the card's width
 * needs, so the row never runs past the frame. Facts that share an icon and tone share a chip: their figures joined
 * with a dot ({@code 2·1·1}), or {@code ×n} for figureless ones, in the order they first came. A wrapped flow is
 * balanced: it takes the narrowest width that still needs no more lines than the widest would, so the last line isn't
 * a lone chip under a long one.
 */
final class RoomIconFlow implements RoomCardLines.Row {
    private static final int ICON = RoomCardLines.ICON, ROW = RoomCardLines.ROW, GAP = RoomCardLines.GAP, FIG_PAD = 2;

    /** One chip: an icon, its figure text (maybe empty), the tone it is drawn in. */
    record Chip(ResourceLocation icon, String figure, RoomCard.Tone tone) {
        int width(Font font) { return ICON + (figure.isEmpty() ? 0 : FIG_PAD + font.width(figure)); }
    }

    private final List<Chip> chips;

    RoomIconFlow(List<RoomCard.Fact> facts) { this.chips = group(facts); }

    /** Facts with the same icon and tone as one chip, figured ones apart from bare ones. */
    static List<Chip> group(List<RoomCard.Fact> facts) {
        record Key(ResourceLocation icon, RoomCard.Tone tone, boolean bare) {}
        Map<Key, List<String>> groups = new LinkedHashMap<>();
        for (RoomCard.Fact f : facts) {
            groups.computeIfAbsent(new Key(f.icon(), f.tone(), f.figure().isEmpty()), k -> new ArrayList<>()).add(f.figure());
        }
        List<Chip> out = new ArrayList<>(groups.size());
        groups.forEach((k, figs) -> out.add(new Chip(k.icon(), k.bare()
                ? (figs.size() > 1 ? "×" + figs.size() : "")
                : String.join("·", figs), k.tone())));
        return out;
    }

    /** The chips' widths broken into lines no wider than {@code max} (a chip wider than that gets a line alone). */
    static List<List<Integer>> lines(int[] widths, int max) {
        List<List<Integer>> lines = new ArrayList<>();
        List<Integer> line = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < widths.length; i++) {
            int add = (line.isEmpty() ? 0 : GAP) + widths[i];
            if (!line.isEmpty() && used + add > max) {
                lines.add(line);
                line = new ArrayList<>();
                used = 0;
                add = widths[i];
            }
            line.add(i);
            used += add;
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    private int[] widths(Font font) {
        int[] w = new int[chips.size()];
        for (int i = 0; i < w.length; i++) w[i] = chips.get(i).width(font);
        return w;
    }

    private static int lineWidth(int[] widths, List<Integer> line) {
        int w = -GAP;
        for (int i : line) w += widths[i] + GAP;
        return Math.max(0, w);
    }

    /** The narrowest width up to {@code max} that wraps into no more lines than {@code max} does. */
    static int balanced(int[] widths, int max) {
        int n = lines(widths, max).size(), lo = 0;
        for (int w : widths) lo = Math.max(lo, Math.min(w, max));
        int hi = max;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (lines(widths, mid).size() <= n) hi = mid;
            else lo = mid + 1;
        }
        return hi;
    }

    @Override
    public int width(Font font) { return width(font, Integer.MAX_VALUE); }

    @Override
    public int width(Font font, int max) {
        int[] w = widths(font);
        int widest = 0;
        for (List<Integer> l : lines(w, balanced(w, max))) widest = Math.max(widest, lineWidth(w, l));
        return widest;
    }

    @Override
    public int height() { return chips.isEmpty() ? 0 : ROW; }

    @Override
    public int height(Font font, int w) { return chips.isEmpty() ? 0 : ROW * lines(widths(font), w).size(); }

    @Override
    public void draw(GuiGraphics g, Font font, int x, int y, int w) {
        int[] widths = widths(font);
        int ty = y;
        for (List<Integer> line : lines(widths, w)) {
            int tx = x;
            for (int i : line) {
                Chip c = chips.get(i);
                RoomGlyphs.draw(g, c.icon(), tx, ty, ICON);
                if (!c.figure().isEmpty()) {
                    g.drawString(font, c.figure(), tx + ICON + FIG_PAD, ty + 1,
                            DuskArt.opaque(RoomCardLines.colour(c.tone())), false);
                }
                tx += widths[i] + GAP;
            }
            ty += ROW;
        }
    }
}
