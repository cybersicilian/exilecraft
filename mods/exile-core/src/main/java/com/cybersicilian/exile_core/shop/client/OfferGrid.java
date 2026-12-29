package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile.rules.Coins;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Geometry only. Signed column counts identify sales (+), bids (-), and filtered rows (0).
 * Prices, stock, affordability and tooltips always come from the live offer at the tile's index. */
final class OfferGrid {
    static final int PAD = 7, TILE_W = 30, TILE_H = 30, COLS = 5, LABEL_H = 12;
    record Tile(int offer, int x, int y, int width) {}
    record Label(boolean buys, int y) {}
    record Layout(List<Tile> tiles, List<Label> labels, int height) {
        int at(double x, double y) {
            for (Tile t : tiles) {
                if (x >= t.x && x < t.x + t.width - 1 && y >= t.y && y < t.y + TILE_H - 1) return t.offer;
            }
            return -1;
        }
    }

    private int[] widths = new int[0];
    private Layout cached = new Layout(List.of(), List.of(), 0);

    static int span(long copper) {
        if (copper < 10_000) return 1;
        Coins.Purse p = Coins.split(copper);
        int parts = (p.diamond() > 0 ? 1 : 0) + (p.sapphire() > 0 ? 1 : 0)
                + (p.topaz() > 0 ? 1 : 0) + (p.garnet() > 0 ? 1 : 0);
        return parts >= 3 ? 2 : 1;
    }

    Layout layout(int count, IntUnaryOperator widthAt) {
        boolean changed = widths.length != count;
        if (changed) widths = new int[count];
        for (int i = 0; i < count; i++) {
            int width = widthAt.applyAsInt(i);
            changed |= width != widths[i];
            widths[i] = width;
        }
        if (!changed) return cached;
        List<Tile> tiles = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        int y = section(false, 0, tiles, labels);
        y = section(true, y, tiles, labels);
        cached = new Layout(List.copyOf(tiles), List.copyOf(labels), y);
        return cached;
    }

    private int section(boolean buys, int y, List<Tile> tiles, List<Label> labels) {
        int column = 0;
        for (int i = 0; i < widths.length; i++) {
            int span = buys ? -widths[i] : widths[i];
            if (span <= 0) continue;
            if (column == 0) {
                labels.add(new Label(buys, y));
                y += LABEL_H;
            } else if (column + span > COLS) {
                column = 0;
                y += TILE_H;
            }
            tiles.add(new Tile(i, PAD + column * TILE_W, y, span * TILE_W));
            column += span;
        }
        return column == 0 ? y : y + TILE_H;
    }
}
