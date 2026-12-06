package com.cybersicilian.exile_wilderness.world.cannon;

import static com.cybersicilian.exile_wilderness.world.cannon.CannonPalette.*;
import static com.cybersicilian.exile_wilderness.world.cannon.CannonPlan.*;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The gun inside the moat: the bore and its pool, the tompion's dais at the bottom of the world, the rifling's ledge
 * spiralling up the bore wall (the Ascent), the barrel and its crown, the footing round its foot with the stair that
 * winds up its outside, the bridges over the moat, and the four chargers on the crown.
 */
final class CannonBarrel {
    private CannonBarrel() {
    }

    /** One column within the moat's outer edge. */
    static void column(KeepCanvas c, int x, int z) {
        double r = radius(x, z);
        double b = bearing(x, z);
        if (r < BORE) {
            bore(c, x, z, r, b);
        } else if (r < BARREL) {
            barrel(c, x, z, r, b);
        } else if (r < FOOTING) {
            footing(c, x, z, r, b);
        } else {
            moat(c, x, z, r);
        }
    }

    private static void bore(KeepCanvas c, int x, int z, double r, double b) {
        c.set(x, FLOOR, z, TILES);
        for (int y = FLOOR + 1; y <= POOL_TOP; y++) {
            c.set(x, y, z, r >= TOMPION ? POOL : r >= TOMPION - 1 ? HATCH_RING : HATCH);
        }
        for (int y = POOL_TOP + 1; y <= CROWN + 4; y++) {
            c.set(x, y, z, KeepCanvas.AIR);
        }
        if (r < LEDGE_IN) {
            return;
        }
        boolean rail = r < LEDGE_IN + 1;
        boolean lamp = rail && b % 30 < 5;
        boolean end = b >= 358.5; // the landing's far end: the turn below lies past it
        for (double walk : ledgeWalks(b)) {
            int top = step(c, x, z, walk, LANDS, STEP, 3);
            if (rail || (end && walk >= CROWN_WALK)) {
                c.set(x, top, z, RAIL);
                if (lamp) {
                    c.set(x, top + 1, z, SOUL_LANTERN);
                }
            }
        }
    }

    /**
     * Lays a step whose walking height is walk, rounded to a half block: a bottom slab on top when it falls between
     * blocks, with thick full blocks under. Returns the first y wholly above the surface.
     */
    static int step(KeepCanvas c, int x, int z, double walk, BlockState body, BlockState slab, int thick) {
        double q = halfStep(walk);
        int n = (int) Math.floor(q);
        boolean half = q - n > 0.25;
        if (half) {
            c.set(x, n, z, slab);
        }
        for (int y = n - 1; y >= n - thick; y--) {
            c.set(x, y, z, body);
        }
        return half ? n + 1 : n;
    }

    private static void barrel(KeepCanvas c, int x, int z, double r, double b) {
        boolean inner = r < BORE + 1;
        boolean outer = r >= BARREL - 1;
        for (int y = BASE; y < CROWN; y++) {
            BlockState s;
            if (inner) {
                double land = b / 60 + y / PITCH;
                s = land - Math.floor(land) < 0.2 ? LANDS : CannonPalette.barrel(x, y, z);
            } else if (outer && isBand(y)) {
                s = BAND;
            } else {
                s = CannonPalette.barrel(x, y, z);
            }
            c.set(x, y, z, s);
        }
        c.set(x, CROWN, z, inner || outer ? LIP : POLISHED);
        boolean landing = b >= LANDING;
        if ((inner || outer) && !landing) {
            c.set(x, CROWN + 1, z, RAIL);
        }
    }

    private static boolean isBand(int y) {
        for (int band : BANDS) {
            if (y == band) {
                return true;
            }
        }
        return false;
    }

    private static void footing(KeepCanvas c, int x, int z, double r, double b) {
        for (int y = DECK; y > BASE; y--) {
            BlockState here = c.get(x, y, z);
            if (y <= WATER && !here.isAir() && here.getFluidState().isEmpty()) {
                break; // down to the sea floor; the rock under it carries the collar
            }
            c.set(x, y, z, y == DECK ? POLISHED : LANDS);
        }
        if (r < BARREL + 1) {
            for (int y = MUZZLE_RING; y <= CROWN; y++) {
                c.set(x, y, z, y == CROWN ? LIP : LANDS); // the muzzle ring, one block proud
            }
        }
        if (r >= FOOTING - 1 && !onBridge(x, z, BRIDGE_HALF)) {
            c.set(x, DECK + 1, z, RAIL);
        }
        if (r < STAIR_OUT) {
            stair(c, x, z, r, b);
        }
    }

    /** The stair round the barrel's outside, a ledge on its wall with a rail on the outer edge. */
    private static void stair(KeepCanvas c, int x, int z, double r, double b) {
        double walk = stairWalk(b);
        if (walk <= DECK + 1.25) {
            return; // the footing itself is the stair's foot
        }
        int top = step(c, x, z, walk, LANDS, STEP, 3);
        for (int y = top; y <= top + 3; y++) {
            c.set(x, y, z, KeepCanvas.AIR); // headroom through the muzzle ring
        }
        boolean end = b >= 358.5; // the landing's far end: the stair's foot lies a turn below
        if (r >= STAIR_OUT - 1 || end) {
            c.set(x, top, z, RAIL);
        }
    }

    private static void moat(KeepCanvas c, int x, int z, double r) {
        boolean deck = onBridge(x, z, BRIDGE_HALF);
        boolean side = !deck && onBridge(x, z, BRIDGE_HALF + 1);
        if (!deck && !side) {
            return; // open water
        }
        c.set(x, DECK, z, deck ? POLISHED : LANDS);
        c.set(x, DECK - 1, z, LANDS);
        if (side) {
            c.set(x, DECK + 1, z, RAIL);
        }
        if (r >= PIER_IN && r < PIER_OUT) {
            for (int y = DECK - 2; y > BASE; y--) {
                BlockState here = c.get(x, y, z);
                if (y <= WATER && !here.isAir() && here.getFluidState().isEmpty()) {
                    break;
                }
                c.set(x, y, z, LANDS);
            }
        }
    }

    /** The four chargers on the crown: a plinth, a pillar, the cradle a key sits in, and four unlit bulbs. */
    static void chargers(KeepCanvas c) {
        for (int bearing : CHARGERS) {
            int[] p = at(CHARGER_R, bearing);
            int cx = p[0];
            int cz = p[1];
            if (!c.touches(cx, cz, 2)) {
                continue;
            }
            c.fill(cx - 2, CROWN + 1, cz - 2, cx + 2, CROWN + 2, cz + 2, PLINTH);
            c.fill(cx - 1, CROWN + 3, cz - 1, cx + 1, CROWN + 6, cz + 1, POLISHED);
            c.fill(cx - 1, CROWN + 7, cz - 1, cx + 1, CROWN + 7, cz + 1, LIP);
            c.set(cx, CROWN + 7, cz, CRADLE);
            for (int dx = -2; dx <= 2; dx += 4) {
                for (int dz = -2; dz <= 2; dz += 4) {
                    c.set(cx + dx, CROWN + 3, cz + dz, GRATE);
                }
            }
        }
    }
}
