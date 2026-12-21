package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.SkyContext;
import com.cybersicilian.exile_core.world.Hearths;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A block entity ticks under the sun over it ({@link SkyContext}): daylight sensors, solar panels and star sights
 * read their own sky. A hearth mouth without its chimney breast does not tick at all ({@link Hearths#canTick}, #3438).
 */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class BlockEntityTickSkyMixin {
    @SuppressWarnings("rawtypes")
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntityTicker;tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void exile$localSky(BlockEntityTicker ticker, Level level, BlockPos pos, BlockState state, BlockEntity be,
                                Operation<Void> tick) {
        if (!Hearths.canTick(level, pos, state)) return;
        if (!LocalSky.local(level)) {
            tick.call(ticker, level, pos, state, be);
            return;
        }
        SkyContext.push(level, pos.getX(), pos.getZ());
        try {
            tick.call(ticker, level, pos, state, be);
        } finally {
            SkyContext.pop();
        }
    }
}
