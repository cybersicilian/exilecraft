package com.cybersicilian.exile_wilderness.world.cannon;

import static com.cybersicilian.exile_wilderness.world.cannon.CannonPalette.*;
import static com.cybersicilian.exile_wilderness.world.cannon.CannonPlan.*;

import com.cybersicilian.exile_core.lore.LoreBooks;
import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Vigil, the ring city of Maserrinth's acolytes round the Cannon's muzzle. It stands on a ring of rock out of the
 * Boundary Seas and steps down toward the sea, so every street and every door faces the bore. Inward to outward: the
 * Kneeling Ring (bone columns, candles, soul fire at the bridgeheads, the cracked Bell), four terraces of houses with a
 * promenade along each, eight streets with stairs between the terraces, and the sea wall with its towers and the
 * north gate. Nobody lives here who breathes.
 */
final class Vigil {
    private Vigil() {
    }

    private static final double SOUTH = 180;

    /** One column from the moat's edge out. */
    static void column(KeepCanvas c, int x, int z) {
        double r = radius(x, z);
        double b = bearing(x, z);
        if (tower(x, z) >= 0) {
            tower(c, x, z);
            return;
        }
        int ring = ring(r);
        if (ring > TOPS.length - 1) {
            if (r < WALL_OUT) {
                wall(c, x, z, r, b);
            } else {
                apron(c, x, z, r);
            }
            return;
        }
        int top = TOPS[ring];
        int street = spoke(x, z);
        double out = RINGS[ring + 1];
        if (street >= 0 && ring < TOPS.length - 1 && r >= out - STAIR_RUN && !(ring == 0 && street * 45 == SOUTH)) {
            int i = (int) Math.floor(r - (out - STAIR_RUN));
            fillDown(c, x, z, top - 4, null);
            CannonBarrel.step(c, x, z, top + 1 - 0.5 * (i + 1), TUFF_BRICKS, TUFF_STEP, 4);
            return;
        }
        fillDown(c, x, z, top, street >= 0 ? POLISHED_TUFF : null);
        boolean edgeIn = ring == 0 && r < MOAT + 1 && !onBridge(x, z, BRIDGE_HALF);
        boolean edgeOut = ring < TOPS.length - 1 && r >= out - 1 && street < 0;
        if (edgeIn || edgeOut) {
            c.set(x, top + 1, z, PARAPET);
        }
        if (ring == 0) {
            kneelingRing(c, x, z, r, street);
        } else if (street < 0 && r >= RINGS[ring] + PROMENADE && r < out - (ring < TOPS.length - 1 ? 1 : 0)) {
            house(c, x, z, r, b, ring, top);
        }
    }

    /** Fills a column from top down to the sea floor: paving (or the given block) on top, rock under. */
    private static void fillDown(KeepCanvas c, int x, int z, int top, BlockState surface) {
        for (int y = top; y > BASE; y--) {
            BlockState here = c.get(x, y, z);
            if (y <= WATER && !here.isAir() && here.getFluidState().isEmpty()) {
                return;
            }
            c.set(x, y, z, y == top ? (surface != null ? surface : paving(x, y, z)) : rock(y));
        }
    }

    /** Candles where the acolytes kneel, in the Kneeling Ring's outer half; none on the streets or the bridges. */
    private static void kneelingRing(KeepCanvas c, int x, int z, double r, int street) {
        if (street >= 0 || r < 44 || r >= RINGS[1] - 1 || onBridge(x, z, BRIDGE_HALF + 2)) {
            return;
        }
        int roll = KeepCanvas.roll(x, 7, z);
        if (roll < 6) {
            c.set(x, DECK + 1, z, candles(roll % 4 + 1));
        }
    }

    /**
     * A house in the row along a terrace: walls of calcite between the streets, cut into houses of about HOUSE_ARC
     * each, a door and two windows on the inner face toward the bore, one window out to sea, a stone bier with a
     * candle in the middle, and a flat slate roof. About three in ten have lost their roofs.
     */
    private static void house(KeepCanvas c, int x, int z, double r, double b, int ring, int top) {
        double ri = RINGS[ring] + PROMENADE;
        double ro = RINGS[ring + 1] - (ring < TOPS.length - 1 ? 1 : 0);
        double rm = (ri + ro) / 2;
        int sector = (int) Math.floor(b / 45);
        double margin = Math.toDegrees(Math.asin((SPOKE_HALF + 1.5) / rm));
        double span = 45 - 2 * margin;
        int count = Math.max(1, (int) Math.round(rm * Math.toRadians(span) / HOUSE_ARC));
        double width = span / count;
        double from = sector * 45 + margin;
        int j = (int) Math.floor((b - from) / width);
        if (j < 0 || j >= count) {
            return; // the alley between a street and the row
        }
        double a0 = from + j * width;
        double a1 = a0 + width;
        double mid = (a0 + a1) / 2;
        double toSide = Math.min(r * Math.toRadians(b - a0), r * Math.toRadians(a1 - b));
        double toMid = Math.abs(r * Math.toRadians(b - mid));
        boolean inner = r - ri < 1;
        boolean outer = ro - r < 1;
        boolean side = toSide < 1;
        boolean ruin = KeepCanvas.roll(ring * 1000 + sector * 50 + j, 7, 13) < 30;
        int wallTop = ruin ? top + 2 + KeepCanvas.roll(x, 5, z) % 4 : top + HOUSE_HIGH;
        if (inner || outer || side) {
            for (int y = top + 1; y <= wallTop; y++) {
                boolean door = inner && toMid < 1 && y <= top + 2;
                boolean window = y == top + 3 && ((inner && toMid >= 2.5 && toMid < 3.5) || (outer && toMid < 1));
                c.set(x, y, z, door || window ? KeepCanvas.AIR : side && (inner || outer) ? CORNER : HOUSE);
            }
        } else {
            c.set(x, top, z, POLISHED_TUFF);
            if (Math.abs(r - rm) < 0.75 && toMid < 0.75) {
                c.set(x, top + 1, z, CHISELED_TUFF); // the bier
                int kept = ruin ? -1 : KeepCanvas.roll(ring * 1000 + sector * 50 + j, 11, 17);
                if (kept >= 0 && kept < WRITINGS.length * 4) {
                    // about one roofed house in eight keeps a writing where its dead would lie (#1964)
                    c.lectern(x, top + 2, z, toBore(x, z), writing(kept / 4));
                } else {
                    c.set(x, top + 2, z, candles(1));
                }
            } else if (ro - r < 2 && KeepCanvas.roll(x, 9, z) < 14) {
                c.set(x, top + 1, z, candles(KeepCanvas.roll(x, 3, z) % 3 + 1));
            }
        }
        if (!ruin) {
            c.set(x, top + HOUSE_HIGH + 1, z, ROOF);
        }
    }

    /**
     * The acolytes' writings (#1964; exile_core/exile/books/vigil_*.json): what they believed and what they waited
     * for, in their own words. Where Maserrinth is now they do not agree on, and no book says.
     */
    private static final String[][] WRITINGS = {
            {"exile_core:vigil_the_count", "The Count"},
            {"exile_core:vigil_what_we_hold", "What We Hold"},
            {"exile_core:vigil_the_empty_bier", "The Empty Bier"}};

    private static ItemStack writing(int i) {
        ItemStack book = new ItemStack(LoreBooks.BOOK.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("book", WRITINGS[i][0]);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        book.set(DataComponents.ITEM_NAME, Component.literal(WRITINGS[i][1]));
        return book;
    }

    /** The way a lectern at (x, z) faces to look at the bore, as the houses' doors do. */
    private static Direction toBore(int x, int z) {
        if (Math.abs(x) > Math.abs(z)) {
            return x > 0 ? Direction.WEST : Direction.EAST;
        }
        return z > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    private static void wall(KeepCanvas c, int x, int z, double r, double b) {
        boolean gate = onLine(x, z, 0, SPOKE_HALF);
        fillDown(c, x, z, WALL_TOP, null);
        for (int y = WALL_TOP; y > WATER - 4; y--) {
            BlockState s = gate && y > TOPS[TOPS.length - 1] && y <= GATE_TOP ? KeepCanvas.AIR
                    : gate && y == TOPS[TOPS.length - 1] ? POLISHED_TUFF
                    : (y - WALL_TOP) % 6 == 0 ? POLISHED_TUFF : TUFF_BRICKS;
            c.set(x, y, z, s);
        }
        if (r >= WALL_OUT - 1 && ((int) Math.floor(r * Math.toRadians(b))) % 2 == 0) {
            c.set(x, WALL_TOP + 1, z, TUFF_BRICKS); // merlons on the seaward edge
        }
    }

    /** The shore outside the wall: a landing stage before the gate, broken rock awash elsewhere. */
    private static void apron(KeepCanvas c, int x, int z, double r) {
        if (onLine(x, z, 0, SPOKE_HALF + 1)) {
            fillDown(c, x, z, r < WALL_OUT + 1 ? WATER + 3 : WATER + 2, POLISHED_TUFF);
            return;
        }
        int roll = KeepCanvas.roll(x, 1, z);
        fillDown(c, x, z, WATER + (roll < 45 ? 1 : 0), roll < 70 ? ROCK : DEEP);
    }

    /** The towers on the wall: one on each street's line but the north, and the gate's pair flanking it. */
    private static double[][] towers() {
        double[][] out = new double[SPOKES + 1][];
        for (int s = 1; s < SPOKES; s++) {
            int[] p = at(TOWER_R, s * 360.0 / SPOKES);
            out[s - 1] = new double[] {p[0], p[1]};
        }
        out[SPOKES - 1] = new double[] {-GATE_TOWER_X, -TOWER_R};
        out[SPOKES] = new double[] {GATE_TOWER_X, -TOWER_R};
        return out;
    }

    private static final double[][] TOWERS = towers();

    private static int tower(int x, int z) {
        for (int i = 0; i < TOWERS.length; i++) {
            if (Math.hypot(x - TOWERS[i][0], z - TOWERS[i][1]) <= TOWER_SIZE) {
                return i;
            }
        }
        return -1;
    }

    private static void tower(KeepCanvas c, int x, int z) {
        double[] t = TOWERS[tower(x, z)];
        double d = Math.hypot(x - t[0], z - t[1]);
        fillDown(c, x, z, TOWER_TOP, POLISHED_TUFF);
        for (int y = TOWER_TOP - 1; y > WATER - 4; y--) {
            c.set(x, y, z, (TOWER_TOP - y) % 8 == 0 ? POLISHED_TUFF : TUFF_BRICKS);
        }
        if (d >= TOWER_SIZE - 1 && Math.floorMod(x + z, 2) == 0) {
            c.set(x, TOWER_TOP + 1, z, TUFF_BRICKS);
        } else if (d < 0.75) {
            c.set(x, TOWER_TOP + 1, z, SOUL_LANTERN);
        }
    }

    // ---- placed things ----------------------------------------------------------------------------------------------

    /** What stands on the city rather than in its columns: lamps, the bone colonnade, the braziers and the Bell. */
    static void features(KeepCanvas c) {
        lamps(c);
        colonnade(c);
        braziers(c);
        bell(c);
    }

    /** A soul lantern on a post every 16 blocks along each terrace's promenade, clear of the streets. */
    private static void lamps(KeepCanvas c) {
        for (int ring = 1; ring < TOPS.length; ring++) {
            double rl = RINGS[ring] + 1;
            int n = (int) Math.round(2 * Math.PI * rl / 16);
            for (int k = 0; k < n; k++) {
                double b = (k + 0.5) * 360.0 / n;
                int[] p = at(rl, b);
                if (spoke(p[0], p[1]) >= 0 || spoke(p[0] + 2, p[1]) >= 0 || spoke(p[0] - 2, p[1]) >= 0
                        || spoke(p[0], p[1] + 2) >= 0 || spoke(p[0], p[1] - 2) >= 0 || !c.touches(p[0], p[1], 0)) {
                    continue;
                }
                int top = TOPS[ring];
                c.set(p[0], top + 1, p[1], PARAPET);
                c.set(p[0], top + 2, p[1], PARAPET);
                c.set(p[0], top + 3, p[1], SOUL_LANTERN);
            }
        }
    }

    /** Bone columns round the Kneeling Ring's inner edge, each with a candle on it; none before the bridges or Bell. */
    private static void colonnade(KeepCanvas c) {
        double rc = MOAT + 2.5;
        int n = (int) Math.round(2 * Math.PI * rc / 6);
        for (int k = 0; k < n; k++) {
            double b = k * 360.0 / n;
            int[] p = at(rc, b);
            if (onBridge(p[0], p[1], BRIDGE_HALF + 3) || spoke(p[0], p[1]) >= 0 || Math.abs(b - SOUTH) < 12
                    || !c.touches(p[0], p[1], 0)) {
                continue;
            }
            for (int y = DECK + 1; y <= DECK + 5; y++) {
                c.set(p[0], y, p[1], BONE);
            }
            c.set(p[0], DECK + 6, p[1], candles(3));
        }
    }

    /** Soul fire on soul soil either side of each bridgehead. */
    private static void braziers(KeepCanvas c) {
        for (int bridge : BRIDGES) {
            double a = Math.toRadians(bridge);
            for (int side = -1; side <= 1; side += 2) {
                double t = side * (BRIDGE_HALF + 2);
                int x = (int) Math.round(Math.sin(a) * (MOAT + 1.5) + Math.cos(a) * t);
                int z = (int) Math.round(-Math.cos(a) * (MOAT + 1.5) + Math.sin(a) * t);
                c.set(x, DECK + 1, z, SOUL_SOIL);
                c.set(x, DECK + 2, z, SOUL_FIRE);
            }
        }
    }

    /**
     * The Bell: a great copper bell lying cracked on its side on the Kneeling Ring due south, its mouth to the bore,
     * its crown overhanging the first terrace. A shell a block thick, a solid crown, and a crack down one flank.
     */
    private static void bell(KeepCanvas c) {
        int z0 = (int) Math.floor(BELL_MOUTH);
        int z1 = (int) Math.ceil(BELL_MOUTH + BELL_LENGTH);
        if (!c.touches(new Rect(-5, 5, z0, z1))) {
            return;
        }
        c.fill(-5, BELL_AXIS - 5, z0, 5, BELL_AXIS + 5, z1, (x, y, z) -> {
            double u = z + 0.5 - BELL_MOUTH;
            double rr = bellRadius(u);
            double rho = Math.hypot(x, y - BELL_AXIS);
            if (rr <= 0 || rho >= rr) {
                return null;
            }
            boolean crown = u >= BELL_LENGTH - 1.5;
            if (!crown && rho < rr - 1.1) {
                return null; // hollow
            }
            double flank = Math.toDegrees(Math.atan2(y - BELL_AXIS, x));
            if (u > 1.5 && Math.abs(flank - (50 + 10 * Math.sin(u * 1.3))) < 7) {
                return KeepCanvas.AIR; // the crack
            }
            return crown ? BELL_CROWN : BELL;
        });
        c.fill(-2, DECK, z0 + 1, 2, DECK, z1 - 2, BELL_BED);
    }
}
