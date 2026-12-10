package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Signal smoke at town gates (#1489; design-calls-vanilla-systems.md item 13, "light a beacon fire"). When a town's
 * road gets its signpost ({@link RoadWorks}), a signal campfire is set on a hay bale beside it, away from the road, lit
 * and fed. Its tall smoke marks the town's end of the road from far off. The town keeps the fire: on each road pass
 * while that end is loaded, a gate fire that has burnt down, or that rain put out, is fed and lit again once the rain
 * stops. A player can still put it out or take it away. Once gone it is not set again, and the town does not tend a
 * fire someone else built.
 */
public final class GateFires {
    private GateFires() {
    }

    /** Sets the gate fire beside {@code sign}, on the side away from {@code end} (the road's end point). */
    static void raise(ServerLevel level, BlockPos sign, BlockPos end) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = sign.relative(d);
            if (at.distManhattan(end) <= sign.distManhattan(end)) continue; // keep the road clear
            if (!level.isLoaded(at)) continue;
            BlockPos hay = new BlockPos(at.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), at.getZ());
            if (Math.abs(hay.getY() - sign.getY()) > 1) continue;
            BlockPos ground = hay.below();
            if (!level.getBlockState(hay).canBeReplaced() || !level.getBlockState(hay.above()).canBeReplaced()
                    || !level.getFluidState(hay).isEmpty() || !level.getFluidState(hay.above()).isEmpty()
                    || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) continue;
            level.setBlock(hay, Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(hay.above(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true)
                    .setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
            light(level, hay.above());
            return;
        }
    }

    /** Feeds and relights the gate fire beside {@code sign} when it is out and the sky over it is dry. */
    static void tend(ServerLevel level, BlockPos sign) {
        if (!level.isLoaded(sign)) return;
        find(level, sign).ifPresent(fire -> {
            BlockState state = level.getBlockState(fire);
            if (state.getValue(CampfireBlock.LIT) || state.getValue(CampfireBlock.WATERLOGGED) || level.isRainingAt(fire.above())) {
                return;
            }
            light(level, fire);
        });
    }

    /** A signal campfire on hay next to the signpost (the hay one below the sign's level up to one above). */
    private static Optional<BlockPos> find(ServerLevel level, BlockPos sign) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int dy = 0; dy <= 2; dy++) {
                BlockPos fire = sign.relative(d).above(dy);
                if (!level.isLoaded(fire)) continue;
                BlockState state = level.getBlockState(fire);
                if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.SIGNAL_FIRE)
                        && level.getBlockState(fire.below()).is(Blocks.HAY_BLOCK)) {
                    return Optional.of(fire);
                }
            }
        }
        return Optional.empty();
    }

    /** Lit with a full store of fuel, so it burns as long as any fed campfire. */
    private static void light(ServerLevel level, BlockPos fire) {
        BlockState state = level.getBlockState(fire);
        if (!(state.getBlock() instanceof CampfireBlock)) return;
        if (level.getBlockEntity(fire) instanceof CampfireBlockEntity be) {
            CampfireFuel fuel = CampfireFuel.of(be);
            fuel.exile$setFuel(FuelTable.campfireMaxEnergy());
            fuel.exile$setBurning(false);
            be.setChanged();
        }
        level.setBlock(fire, state.setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL);
        level.getChunkSource().getLightEngine().checkBlock(fire);
    }
}
