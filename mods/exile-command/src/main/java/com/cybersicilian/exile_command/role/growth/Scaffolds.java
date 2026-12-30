package com.cybersicilian.exile_command.role.growth;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A building going up stands in its scaffolding (Ian 2026-12-11, "add mechanisms"; Millénaire's construction sites):
 * a pole at each outside corner of the footprint, from the ground to a block over the highest course laid so far, so a
 * town's works are seen from across the valley and a player knows a house is rising, not ruined. Poles are the
 * building's style's wood ({@link #POLE}); they rise as the work does and are struck when the stage stands. A pole
 * goes only where nothing stands, and only a pole is ever taken away again, so a player's block is never touched.
 * Set every growth pass ({@link TownGrowth#GROW_EVERY}), not every step.
 */
final class Scaffolds {
    /** The highest a pole stands over the site's base, so a tower's scaffold does not climb forever. */
    static final int MOST = 24;

    /** Each style's scaffold pole, by the wood its plans build in. */
    static final Map<String, BlockState> POLE = Map.of(
            "norman", Blocks.SPRUCE_FENCE.defaultBlockState(),
            "japanese", Blocks.BAMBOO_FENCE.defaultBlockState(),
            "mayan", Blocks.JUNGLE_FENCE.defaultBlockState(),
            "inuits", Blocks.SPRUCE_FENCE.defaultBlockState(),
            "indian", Blocks.ACACIA_FENCE.defaultBlockState(),
            "seljuk", Blocks.OAK_FENCE.defaultBlockState(),
            "byzantines", Blocks.DARK_OAK_FENCE.defaultBlockState());

    private Scaffolds() {
    }

    static BlockState pole(Blueprint bp) {
        return POLE.getOrDefault(bp.style(), Blocks.OAK_FENCE.defaultBlockState());
    }

    /** Raises a work's poles to its highest laid course; true when a pole went up. */
    static boolean raise(ServerLevel level, TownBuilds.Site site, TownBuilds.Work work, BuildWork.Job job, TownPlan.Ground ground) {
        if (!work.grounded || work.cursor == 0) return false;
        List<StageSteps.Step> steps = job.steps();
        int top = Integer.MIN_VALUE;
        for (int i = 0; i < Math.min(work.cursor, steps.size()); i++) {
            if (!steps.get(i).state().isAir()) top = Math.max(top, steps.get(i).rel().getY());
        }
        if (top == Integer.MIN_VALUE) return false;
        Blueprint.Stage first = job.variant().stage(0).orElse(null);
        if (first == null) return false;
        int[] fp = StageSteps.footprint(first.size(), site.rotation);
        int x0 = site.origin.getX() - 1, z0 = site.origin.getZ() - 1, x1 = site.origin.getX() + fp[0], z1 = site.origin.getZ() + fp[1];
        int ceiling = Math.min(top + 1, site.origin.getY() + MOST);
        BlockState pole = pole(job.blueprint());
        boolean raised = false;
        for (int[] c : new int[][] {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}}) {
            if (!level.isLoaded(new BlockPos(c[0], site.origin.getY(), c[1]))) continue;
            for (int y = ground.surface(c[0], c[1]); y <= ceiling; y++) {
                BlockPos p = new BlockPos(c[0], y, c[1]);
                BlockState now = level.getBlockState(p);
                if (now.is(pole.getBlock())) continue;
                if (!now.isAir()) break; // a wall, a roof or someone's block: the pole stops under it
                if (!level.isUnobstructed(pole, p, net.minecraft.world.phys.shapes.CollisionContext.empty())
                        || !level.setBlock(p, pole, Block.UPDATE_CLIENTS)) break;
                work.scaffold.add(p.asLong());
                raised = true;
            }
        }
        return raised;
    }

    /** Strikes a finished work's poles: only the poles it raised, and only where a pole still stands. */
    static void strike(ServerLevel level, TownBuilds.Work work) {
        for (long l : work.scaffold) {
            BlockPos p = BlockPos.of(l);
            if (!level.isLoaded(p)) continue;
            BlockState now = level.getBlockState(p);
            if (now.getBlock() instanceof net.minecraft.world.level.block.FenceBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        work.scaffold.clear();
    }
}
