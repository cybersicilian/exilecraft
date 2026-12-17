package com.cybersicilian.exile_legends.reeve;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where each sheet hangs on a notice board: tall posters take a place of the grid each, slips share one two at a time,
 * and what does not fit goes on the next page. The renderer draws by it and the reader's pointer is read by it, so they
 * always agree. Measured in sheet units ({@link #UNITS} to a block) from the cork's upper left corner, y down. Pure Java.
 */
public final class BoardLayout {
    /** A place's size, and how many units a block is across on a full-size board. */
    public static final int PLACE_W = 40, PLACE_H = 60, UNITS = 64;
    /** A tall poster's and a slip's size within their place. */
    public static final int SHEET_W = 38, TALL_H = 57, SLIP_H = 27;

    /** The two sizes of board: places across and down, and the cork's size and lower left corner in blocks from the foot's middle. */
    public enum Size {
        BIG(4, 2, 1f / UNITS, -1.25f, 0.75f), SMALL(2, 1, 0.6f / UNITS, -0.375f, 0.21875f);

        public final int cols, rows;
        /** One unit in blocks. */
        public final float unit;
        /** The cork's left edge from the foot's middle, and its lower edge from the ground, in blocks. */
        public final float left, low;

        Size(int cols, int rows, float unit, float left, float low) {
            this.cols = cols;
            this.rows = rows;
            this.unit = unit;
            this.left = left;
            this.low = low;
        }

        public int wide() {
            return cols * PLACE_W;
        }

        public int high() {
            return rows * PLACE_H;
        }
    }

    /** Sheet {@code index}'s place on its page: its upper left corner and size. */
    public record Spot(int index, float x, float y, float w, float h) {
        boolean holds(float px, float py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private BoardLayout() {}

    /** The sheets dealt onto pages in order; {@code tall} says which are posters. One empty page when there are none. */
    public static List<List<Spot>> pages(List<Boolean> tall, Size size) {
        List<List<Spot>> pages = new ArrayList<>();
        List<Spot> page = new ArrayList<>();
        int next = 0, half = -1;   // the next free place, and a place with its lower half free
        float in = (PLACE_W - SHEET_W) / 2f;
        for (int i = 0; i < tall.size(); i++) {
            boolean big = tall.get(i);
            if (!big && half >= 0) {
                page.add(new Spot(i, x(half, size) + in, y(half, size) + PLACE_H / 2f + 1, SHEET_W, SLIP_H));
                half = -1;
                continue;
            }
            if (next == size.cols * size.rows) {
                pages.add(page);
                page = new ArrayList<>();
                next = 0;
                half = -1;
            }
            page.add(new Spot(i, x(next, size) + in, y(next, size) + 1.5f, SHEET_W, big ? TALL_H : SLIP_H));
            if (!big) half = next;
            next++;
        }
        pages.add(page);
        return pages;
    }

    private static float x(int place, Size size) {
        return place % size.cols * PLACE_W;
    }

    private static float y(int place, Size size) {
        return (float) (place / size.cols) * PLACE_H;
    }

    /** The sheet under a point of the cork on this page. */
    public static Optional<Spot> at(List<Spot> page, float x, float y) {
        return page.stream().filter(s -> s.holds(x, y)).findFirst();
    }
}
