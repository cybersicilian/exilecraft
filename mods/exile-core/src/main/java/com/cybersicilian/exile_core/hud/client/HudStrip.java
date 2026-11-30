package com.cybersicilian.exile_core.hud.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * The plate's side strip: small icons for what you wear, in a narrow plate of the same face against the main
 * plate's left edge, so the HUD stays one instrument in one corner. Worn armour comes first (#326), then accessories
 * (#281, from the Curios compat); each source starts its own column, filled top down, and columns are added leftward.
 * A piece's bar runs under its icon, a spent piece is veiled and crossed in red, and a cooldown darkens the icon.
 */
public final class HudStrip {
    /** What a source of badges reads each frame; an empty list shows nothing. */
    @FunctionalInterface
    public interface Source {
        List<HudBadge> read(LocalPlayer player, float partialTick);
    }

    /** Source order, nearest the plate first. */
    public static final int ORDER_ARMOUR = 0, ORDER_CURIOS = 10;
    static final int ICON = HudStripLayout.ICON, ROW = HudStripLayout.ROW, COLUMN = HudStripLayout.COLUMN;
    static final int BROKEN = 0xFFB8352B;

    record Entry(ResourceLocation id, int order, Source source) {}

    static final List<Entry> SOURCES = new ArrayList<>();

    private HudStrip() {}

    /** Adds (or replaces, by id) a source of badges. Client side only; call it during client setup. */
    public static synchronized void add(ResourceLocation id, int order, Source source) {
        SOURCES.removeIf(e -> e.id.equals(id));
        SOURCES.add(new Entry(id, order, source));
        SOURCES.sort(Comparator.comparingInt(Entry::order));
    }

    /** Each source's badges, in order, leaving out sources with nothing to show. */
    static synchronized List<List<HudBadge>> read(LocalPlayer p, float partialTick) {
        List<List<HudBadge>> out = new ArrayList<>(SOURCES.size());
        for (Entry e : SOURCES) {
            List<HudBadge> b = e.source.read(p, partialTick);
            if (b != null && !b.isEmpty()) out.add(b);
        }
        return out;
    }

    /** How many icons fit one column of a plate whose inside is {@code innerH} tall. */
    static int rows(int innerH) {
        return HudStripLayout.rows(innerH, HudPlate.PAD);
    }

    static int columns(List<List<HudBadge>> groups, int rows) {
        return HudStripLayout.columns(groups.stream().map(List::size).toList(), rows);
    }

    /** The strip's whole width, bezel included; 0 with nothing to show. */
    static int width(int columns) {
        return HudStripLayout.width(columns, HudPlate.PAD, Bezel.INSET);
    }

    /** Draws the strip with its top right at {@code right}, {@code y}, {@code h} tall (the main plate's height). */
    static void render(GuiGraphics g, HudFace f, List<List<HudBadge>> groups, int rows, int right, int y, int w, int h, long now) {
        int x = right - w, ix = x + Bezel.INSET, iy = y + Bezel.INSET, innerW = w - Bezel.INSET * 2, innerH = h - Bezel.INSET * 2;
        f.plate(g, ix, iy, innerW, innerH, now);
        int col = 0;
        for (List<HudBadge> group : groups) {
            for (int i = 0; i < group.size(); i++) {
                int c = col + i / rows;
                badge(g, f, group.get(i), HudStripLayout.iconX(ix + innerW, HudPlate.PAD, c),
                        HudStripLayout.iconY(iy, HudPlate.PAD, i % rows));
            }
            col += HudStripLayout.columnsOf(group.size(), rows);
        }
        f.overlay(g, ix, iy, innerW, innerH, now);
        Bezel.frame(g, x, y, w, h);
    }

    static void badge(GuiGraphics g, HudFace f, HudBadge b, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(ICON / 16f, ICON / 16f, 1f);
        g.renderItem(b.icon(), 0, 0);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // over the item
        if (b.cooldown() > 0f) {
            int cd = HudStripLayout.cooldownHeight(b.cooldown());
            g.fill(x, y + ICON - cd, x + ICON, y + ICON, 0x99000000);
        }
        if (b.broken()) {
            g.fill(x, y, x + ICON, y + ICON, Bezel.fade(f.ground(), 150));
            HudFace.line(g, x, y, x + ICON - 1, y + ICON - 1, BROKEN);
            HudFace.line(g, x + ICON - 1, y, x, y + ICON - 1, BROKEN);
        }
        if (HudStripLayout.showsBar(b.left())) {
            g.fill(x, y + ICON, x + ICON, y + ICON + 1, 0xFF000000);
            g.fill(x, y + ICON, x + HudStripLayout.barFill(b.left()), y + ICON + 1, 0xFF000000 | b.barColour());
        }
        g.pose().popPose();
    }
}
