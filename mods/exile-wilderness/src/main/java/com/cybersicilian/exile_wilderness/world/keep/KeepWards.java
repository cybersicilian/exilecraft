package com.cybersicilian.exile_wilderness.world.keep;

import static com.cybersicilian.exile_wilderness.world.keep.KeepPlan.*;
import static com.cybersicilian.exile_wilderness.world.keep.KeepPalette.*;

import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import net.minecraft.core.Direction;

/**
 * The keep's approach and its walls: the Causeway over the lava, the Forecourt, the curtain with its gate and gate
 * towers, the Bailey's side walls, corner towers and colliers' yard, and the inner wall with the Pit Gate.
 */
final class KeepWards {
    private KeepWards() {
    }

    static void build(KeepCanvas c) {
        causeway(c);
        forecourt(c);
        curtain(c);
        bailey(c);
        innerWall(c);
    }

    // ---- the approach -------------------------------------------------------------------------------------------

    private static void causeway(KeepCanvas c) {
        if (!c.touches(new Rect(-CAUSEWAY_HALF, CAUSEWAY_HALF, CAUSEWAY_NORTH, CAUSEWAY_SOUTH))) {
            return;
        }
        int h = CAUSEWAY_HALF;
        for (int z = CAUSEWAY_NORTH; z <= CAUSEWAY_SOUTH; z++) {
            int p = (z - CAUSEWAY_NORTH) % ARCH;
            if (p >= ARCH - 3) {
                c.fill(-h, BED, z, h, FLOOR - 1, z, KeepPalette::wall); // a pier, down to the cavern's bed
            } else {
                double t = (p - 7.0) / 7.5;
                int drop = (int) Math.round(5 * t * t);
                c.fill(-h, FLOOR - 1 - drop, z, h, FLOOR - 1, z, KeepPalette::wall); // the arch's soffit
            }
            c.fill(-h + 1, FLOOR, z, h - 1, FLOOR, z, KeepPalette::paving);
            c.set(-h, FLOOR, z, BRICKS);
            c.set(h, FLOOR, z, BRICKS);
            for (int side : new int[] {-h, h}) {
                if (z % 16 == 7) {
                    c.fill(side, 0, z, side, 1, z, BRICKS);
                    c.brazier(side, 2, z);
                } else if (z % 8 == 3) {
                    c.set(side, 0, z, POST);
                    c.set(side, 1, z, LANTERN);
                } else {
                    c.set(side, 0, z, POST);
                }
            }
        }
        // The mouth in the cavern wall at the far end, so the Causeway always opens onto the cavern's caves.
        c.fill(-h + 1, 0, MOUTH, h - 1, 7, CAUSEWAY_SOUTH, (x, y, z) -> c.get(x, y, z).isAir() ? null : KeepCanvas.AIR);
        c.fill(-h, 8, MOUTH, h, 8, CAUSEWAY_SOUTH, (x, y, z) -> c.get(x, y, z).isAir() ? null : BRICKS);
    }

    private static void forecourt(KeepCanvas c) {
        if (!c.touches(FORECOURT)) {
            return;
        }
        c.fill(FORECOURT.minX(), FLOOR, FORECOURT.minZ(), FORECOURT.maxX(), FLOOR, FORECOURT.maxZ(), KeepPalette::paving);
        for (int x = FORECOURT.minX(); x <= FORECOURT.maxX(); x++) {
            for (int z = FORECOURT.minZ(); z <= FORECOURT.maxZ(); z++) {
                c.found(x, FLOOR, z, 12, BLACKSTONE);
            }
        }
        for (int side : new int[] {-7, 7}) {
            c.fill(side, 0, FORECOURT.maxZ() - 2, side, 2, FORECOURT.maxZ() - 2, BRICKS);
            c.brazier(side, 3, FORECOURT.maxZ() - 2);
        }
        KeepColossus.build(c, -COLOSSUS_X, COLOSSUS_Z);
        KeepColossus.build(c, COLOSSUS_X, COLOSSUS_Z);
    }

    // ---- the outer ward -----------------------------------------------------------------------------------------

    private static void curtain(KeepCanvas c) {
        if (c.touches(CURTAIN)) {
            wallBox(c, CURTAIN, CURTAIN_TOP);
            gate(c, CURTAIN.minZ(), CURTAIN.maxZ(), GATE_HALF, GATE_TOP, true);
        }
        for (int s : new int[] {-1, 1}) {
            tower(c, s * GATE_TOWER_X, GATE_TOWER_Z, GATE_TOWER_R, GATE_TOWER_TOP);
            Rect side = new Rect(Math.min(s * SIDE_WALL_IN, s * SIDE_WALL_OUT), Math.max(s * SIDE_WALL_IN, s * SIDE_WALL_OUT),
                    BAILEY.minZ(), BAILEY.maxZ());
            if (c.touches(side)) {
                wallBox(c, side, CURTAIN_TOP);
            }
            for (int cz : CORNER_Z) {
                tower(c, s * CORNER_X, cz, CORNER_R, CORNER_TOP);
            }
        }
    }

    /** The colliers' yard: paving and its road, lean-to sheds along the side walls, smoking clamps and timber. */
    private static void bailey(KeepCanvas c) {
        if (!c.touches(BAILEY)) {
            return;
        }
        Rect b = BAILEY;
        c.fill(b.minX(), FLOOR, b.minZ(), b.maxX(), FLOOR, b.maxZ(), (x, y, z) -> Math.abs(x) <= 4 ? BRICKS : paving(x, y, z));
        for (int s : new int[] {-1, 1}) {
            for (int[] span : new int[][] {{11, 19}, {22, 30}, {33, 38}}) {
                shed(c, s, span[0], span[1]);
            }
            clampMound(c, s * 18, 17);
            clampMound(c, s * 18, 31);
            for (int z : new int[] {12, 35}) {
                int x0 = Math.min(s * 27, s * 32);
                c.fill(x0, 0, z, x0 + 5, 1, z + 1, log(OAK_LOG, Direction.Axis.X));
            }
        }
    }

    private static void shed(KeepCanvas c, int s, int z0, int z1) {
        int front = s * 38;
        int back = s * 45;
        int x0 = Math.min(front, back);
        int x1 = Math.max(front, back);
        c.fill(back, 0, z0, back, 3, z1, MUD_BRICKS);
        c.fill(x0, 0, z0, x1, 3, z0, (x, y, z) -> x == front ? log(BEARER, Direction.Axis.Y) : MUD_BRICKS);
        c.fill(x0, 0, z1, x1, 3, z1, (x, y, z) -> x == front ? log(BEARER, Direction.Axis.Y) : MUD_BRICKS);
        c.fill(x0, 4, z0, x1, 4, z1, ROOF);
        c.fill(back - s, 0, z0 + 1, back - s, 1, z0 + 3, COAL);
        c.set(back - s, 0, z1 - 1, BARREL);
    }

    /** A charcoal clamp: a mound of earth over a burning stack, an ember seam or two, smoke from its crown. */
    private static void clampMound(KeepCanvas c, int cx, int cz) {
        int r = 4;
        c.fill(cx - r, 0, cz - r, cx + r, 3, cz + r, (x, y, z) -> {
            double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz) + 1.69 * y * y);
            return d > r ? null : d > r - 1.2 ? clamp(x, y, z) : COAL;
        });
        c.set(cx, 4, cz, CAMPFIRE);
    }

    // ---- the inner ward's wall ----------------------------------------------------------------------------------

    private static void innerWall(KeepCanvas c) {
        if (c.touches(INNER_WALL)) {
            wallBox(c, INNER_WALL, INNER_TOP);
            gate(c, INNER_WALL.minZ(), INNER_WALL.maxZ(), PIT_GATE_HALF, PIT_GATE_TOP, false);
        }
    }

    // ---- shared shapes ------------------------------------------------------------------------------------------

    /** A solid wall from the plinth to top, founded on the rock, with spiked merlons. */
    static void wallBox(KeepCanvas c, Rect r, int top) {
        c.fill(r.minX(), 0, r.minZ(), r.maxX(), top, r.maxZ(), KeepPalette::wall);
        for (int x = r.minX(); x <= r.maxX(); x++) {
            for (int z = r.minZ(); z <= r.maxZ(); z++) {
                c.found(x, 0, z, 16, BLACKSTONE);
            }
        }
        c.crenels(r, top + 1, KeepPalette::wall, x -> false);
        for (int x = r.minX(); x <= r.maxX(); x++) {
            for (int z = r.minZ(); z <= r.maxZ(); z++) {
                boolean rim = x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ();
                if (rim && ((x + z) & 1) == 0 && KeepCanvas.roll(x, top, z) < 18) {
                    c.set(x, top + 2, z, SPIKE);
                }
            }
        }
    }

    /** An arched passage through a wall running east-west, framed in chiseled stone; a raised portcullis if asked. */
    static void gate(KeepCanvas c, int z0, int z1, int half, int top, boolean portcullis) {
        c.fill(-half, 0, z0, half, top, z1, (x, y, z) -> y <= archTop(x, top) ? KeepCanvas.AIR : null);
        c.fill(-half, FLOOR, z0, half, FLOOR, z1, KeepPalette::paving);
        for (int z : new int[] {z0, z1}) {
            c.fill(-half - 1, 0, z, half + 1, top + 2, z, (x, y, zz) -> {
                boolean jamb = Math.abs(x) == half + 1 && y <= archTop(half, top);
                boolean head = Math.abs(x) <= half && y == archTop(x, top) + 1;
                return jamb || head ? CHISELED : null;
            });
        }
        if (portcullis) {
            int mid = (z0 + z1) / 2;
            c.fill(-half, 0, mid, half, top, mid + 1, (x, y, z) -> y >= archTop(x, top) - 2 && y <= archTop(x, top) ? BARS : null);
        }
    }

    private static int archTop(int x, int top) {
        return top - (x * x) / 12;
    }

    /** An octagonal tower, solid, founded, with glowing slit windows, spiked merlons and a brazier on top. */
    static void tower(KeepCanvas c, int cx, int cz, int r, int top) {
        if (!c.touches(cx, cz, r)) {
            return;
        }
        int cut = r + r / 2;
        c.fill(cx - r, 0, cz - r, cx + r, top, cz + r,
                (x, y, z) -> Math.abs(x - cx) + Math.abs(z - cz) <= cut ? KeepPalette.wall(x, y, z) : null);
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                int dx = Math.abs(x - cx);
                int dz = Math.abs(z - cz);
                if (dx + dz > cut) {
                    continue;
                }
                c.found(x, 0, z, 16, BLACKSTONE);
                boolean rim = dx == r || dz == r || dx + dz >= cut;
                if (rim && ((x + z) & 1) == 0) {
                    c.set(x, top + 1, z, KeepPalette.wall(x, top + 1, z));
                    if (KeepCanvas.roll(x, top, z) < 30) {
                        c.set(x, top + 2, z, SPIKE);
                    }
                }
            }
        }
        c.brazier(cx, top + 1, cz);
        for (int y = 12; y < top - 4; y += 12) {
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                c.set(cx + d[0] * r, y, cz + d[1] * r, BARS);
                c.set(cx + d[0] * r, y + 1, cz + d[1] * r, BARS);
                c.set(cx + d[0] * (r - 1), y, cz + d[1] * (r - 1), GLOW);
                c.set(cx + d[0] * (r - 1), y + 1, cz + d[1] * (r - 1), GLOW);
            }
        }
    }
}
