package com.cybersicilian.exile.compat.mixin.trmt;

import com.cybersicilian.exile_commons.world.RoadWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A charted road holds its wear (#2887). The Roads More Travelled lets worn grass, dirt and sand grow back when nobody
 * walks them for a few days; on a road charted with Via Romana (Exile Commons' {@code RoadNetwork#charted}) they stay
 * worn, so a desire line once charted keeps looking like the road it is. Only the open-sky case is held: with a block
 * set on top, or sand left hanging, TRMT's own handling runs as before.
 */
@Pseudo
@Mixin(targets = {"milkucha.trmt.block.ErodedGrassBlock", "milkucha.trmt.block.ErodedDirtBlock",
        "milkucha.trmt.block.ErodedSandBlock"}, remap = false)
public abstract class ChartedRoadHoldsMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$chartedRoadHolds(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
            CallbackInfo ci) {
        if (!level.getBlockState(pos.above()).isAir()) return;
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return;
        if (RoadWorks.network.charted(level, pos)) ci.cancel();
    }
}
