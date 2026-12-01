package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The ziggurat's masonry, cell by cell, relative to its centre column and plinth top: plinth, floor slabs, walls,
 * terraces with parapets, the south gate, the roof and the apex shrine. All of it is the vanilla sandstone family,
 * so a spent ziggurat demolishes into plain sandstone with nothing of worth in its walls. Rooms are air here; what
 * stands in them is {@link ZigguratLayout}'s.
 */
final class ZigguratShell {
    /** Up to this height everything on the plinth that isn't masonry is cleared to air (dunes, plants). */
    static final int CLEAR_HEIGHT = 12;
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    static final BlockState SANDSTONE = Blocks.SANDSTONE.defaultBlockState();
    static final BlockState CUT = Blocks.CUT_SANDSTONE.defaultBlockState();
    static final BlockState CHISELED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    static final BlockState SMOOTH = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    static final BlockState PARAPET = Blocks.SANDSTONE_WALL.defaultBlockState();

    private ZigguratShell() {
    }

    /** How far out (Chebyshev) the build touches at a height; nothing beyond it is written. */
    static int extent(int dy) {
        if (dy <= CLEAR_HEIGHT) {
            return ZigguratPlan.plinthHalf();
        }
        int roof = ZigguratPlan.roofY();
        if (dy > roof) {
            return 4;
        }
        if (dy == roof) {
            return ZigguratPlan.outerHalf(ZigguratPlan.FLOORS);
        }
        int floor = dy / ZigguratPlan.FLOOR_HEIGHT + 1;
        int ly = dy % ZigguratPlan.FLOOR_HEIGHT;
        return ly <= 1 && floor > 1 ? ZigguratPlan.outerHalf(floor - 1) : ZigguratPlan.outerHalf(floor);
    }

    /** The shell's block at a cell, or null to leave the world's block as it is. */
    static BlockState at(int dx, int dy, int dz) {
        int r = Math.max(Math.abs(dx), Math.abs(dz));
        if (dy <= 0) {
            return plinth(r, dy);
        }
        int roof = ZigguratPlan.roofY();
        if (dy > roof) {
            return shrine(dx, dy - roof, dz);
        }
        int floor = dy / ZigguratPlan.FLOOR_HEIGHT + 1;
        int ly = dy % ZigguratPlan.FLOOR_HEIGHT;
        BlockState s = ly == 0 ? slab(floor, r, dx, dz) : room(floor, ly, r, dx, dz);
        if (s == null && dy <= CLEAR_HEIGHT) {
            return AIR;
        }
        return s;
    }

    private static BlockState plinth(int r, int dy) {
        if (r > ZigguratPlan.plinthHalf()) {
            return null;
        }
        if (dy < 0) {
            return SANDSTONE;
        }
        if (r == ZigguratPlan.plinthHalf()) {
            return CUT;
        }
        return r <= ZigguratPlan.interiorHalf(1) ? floorTile(r) : SMOOTH;
    }

    /** The slab of a floor (or the roof, floor 28): the room's tiles, the wall's base and the terrace walk below. */
    private static BlockState slab(int floor, int r, int dx, int dz) {
        if (floor > ZigguratPlan.FLOORS) {
            return r <= ZigguratPlan.outerHalf(ZigguratPlan.FLOORS) ? SMOOTH : null;
        }
        int reach = ZigguratPlan.outerHalf(floor - 1);
        if (r > reach) {
            return null;
        }
        if (r <= ZigguratPlan.interiorHalf(floor)) {
            return floorTile(r);
        }
        return r > ZigguratPlan.outerHalf(floor) ? SMOOTH : SANDSTONE;
    }

    /** Concentric bands of smooth and cut sandstone, chiseled at the centre dais. */
    private static BlockState floorTile(int r) {
        if (r <= 1) {
            return CHISELED;
        }
        return r % 4 == 0 ? CUT : SMOOTH;
    }

    private static BlockState room(int floor, int ly, int r, int dx, int dz) {
        int inner = ZigguratPlan.interiorHalf(floor), outer = ZigguratPlan.outerHalf(floor);
        if (r <= inner) {
            return AIR;
        }
        if (r > outer) {
            // The terrace walk below this floor: a parapet at its rim, a crystal at each corner.
            int below = floor > 1 ? ZigguratPlan.outerHalf(floor - 1) : outer;
            if (ly == 1 && below > outer && r == below) {
                boolean corner = Math.abs(dx) == below && Math.abs(dz) == below;
                return corner ? ZigguratRegistry.GLIMMER_CRYSTAL.get().defaultBlockState() : PARAPET;
            }
            return null;
        }
        if (floor == 1 && Math.abs(dx) <= 1 && dz > inner && ly <= 4) {
            return AIR; // the south gate
        }
        if (floor == 1 && Math.abs(dx) <= 2 && dz > inner && ly == 5) {
            return CHISELED; // its lintel
        }
        boolean corner = Math.abs(dx) == outer && Math.abs(dz) == outer;
        if (r == outer) {
            if (corner) {
                return SMOOTH;
            }
            // A glyph band round each terrace's middle floor, a plain band on the others.
            int along = Math.abs(dx) == outer ? dz : dx;
            boolean band = ly == 3 && (floor - 1) % ZigguratPlan.FLOORS_PER_TERRACE == 1;
            return band && Math.floorMod(along, 2) == 0 ? CHISELED : CUT;
        }
        if (r == inner + 1) {
            int along = Math.abs(dx) == inner + 1 ? dz : dx;
            return ly == 2 && Math.floorMod(along, 4) == 0 ? CHISELED : CUT;
        }
        return SANDSTONE;
    }

    /** A small open pavilion on the roof, round a crystal on a chiseled pedestal. */
    private static BlockState shrine(int dx, int up, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz), r = Math.max(ax, az);
        if (up <= 5) {
            if (ax == 3 && az == 3) {
                return CUT;
            }
            if (dx == 0 && dz == 0) {
                return up == 1 ? CHISELED : up == 2 ? ZigguratRegistry.GLIMMER_CRYSTAL.get().defaultBlockState() : AIR;
            }
            if (up == 5 && ax == 2 && az == 2) {
                return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            }
            return r <= 4 ? AIR : null;
        }
        if (up == 6) {
            return r <= 4 ? SMOOTH : null;
        }
        if (up == 7) {
            return r <= 2 ? CUT : null;
        }
        if (up == 8) {
            return r == 0 ? CHISELED : null;
        }
        return up == 9 && r == 0 ? ZigguratRegistry.GLIMMER_CRYSTAL.get().defaultBlockState() : null;
    }
}
