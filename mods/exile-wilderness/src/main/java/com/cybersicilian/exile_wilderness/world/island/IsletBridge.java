package com.cybersicilian.exile_wilderness.world.island;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A plank bridge from an island out to one of its islets (docs/welkin.md, "Floating islands"): three planks wide,
 * sagging a little in the middle, in half-block steps so it is walked, not climbed, with fence posts along its sides.
 * Only an islet level enough with the island gets one (a rise of at most one block in two); the island's JSON says
 * how often ({@code bridges}). Verb: cross.
 */
final class IsletBridge {
    private static final BlockState DECK = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState HALF = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    private static final BlockState POST = Blocks.SPRUCE_FENCE.defaultBlockState();

    private IsletBridge() {
    }

    static void draw(WorldGenLevel level, BoundingBox box, IslandPlan plan, IslandShape shape, IslandPlan.Islet islet) {
        double a = Math.atan2(islet.dz(), islet.dx());
        double s = shape.rim(a) - 2;
        double sx = Math.cos(a) * s;
        double sz = Math.sin(a) * s;
        IslandShape is = plan.isletShape(islet);
        double e = is.rim(a + Math.PI) - 1.5;
        double ex = islet.dx() - Math.cos(a) * e;
        double ez = islet.dz() - Math.sin(a) * e;
        Integer from = ground(shape, sx, sz, 0);
        Integer to = ground(is, ex - islet.dx(), ez - islet.dz(), islet.dy());
        double len = Math.hypot(ex - sx, ez - sz);
        if (from == null || to == null || len < 2) {
            return;
        }
        double rise = to - from;
        if (Math.abs(rise) > 0.5 * len) {
            return;
        }
        double sag = Math.min(1.5, (0.5 * len - Math.abs(rise)) / 4);
        double px = -Math.sin(a);
        double pz = Math.cos(a);
        BlockPos o = plan.origin();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int steps = (int) Math.ceil(len * 4);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double x = sx + (ex - sx) * t;
            double z = sz + (ez - sz) * t;
            // the walking surface, in half blocks: a full plank under a whole height, a slab under a half
            double surface = Math.round((from + 1 + rise * t - sag * 4 * t * (1 - t)) * 2) / 2.0;
            int floor = (int) Math.floor(surface);
            boolean half = surface != floor;
            boolean post = i % 12 == 0 && !half;
            for (int w = -1; w <= 1; w++) {
                int cx = (int) Math.round(x + px * w);
                int cz = (int) Math.round(z + pz * w);
                put(level, box, at.set(o.getX() + cx, o.getY() + (half ? floor : floor - 1), o.getZ() + cz), half ? HALF : DECK);
                if (post && w != 0) {
                    put(level, box, at.set(o.getX() + cx, o.getY() + floor, o.getZ() + cz), POST);
                }
            }
        }
    }

    /** The top's height under a point of a shape, raised by dy, or null off its ground or in its water. */
    private static Integer ground(IslandShape shape, double x, double z, int dy) {
        int ix = (int) Math.round(x);
        int iz = (int) Math.round(z);
        if (!shape.inside(ix, iz) || shape.water(ix, iz) > 0) {
            return null;
        }
        return shape.top(ix, iz) + dy;
    }

    private static void put(WorldGenLevel level, BoundingBox box, BlockPos at, BlockState s) {
        if (box.isInside(at)) {
            level.setBlock(at, s, 2);
        }
    }
}
