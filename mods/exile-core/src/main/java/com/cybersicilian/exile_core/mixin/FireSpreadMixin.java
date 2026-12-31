package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.crime.FireSpread;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FireBlock.class)
abstract class FireSpreadMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean exile$spread(ServerLevel level, BlockPos to, BlockState s, int flags, Operation<Boolean> write,
            @Local(argsOnly = true) BlockPos from) {
        boolean placed = write.call(level, to, s, flags);
        if (placed) FireSpread.spread(level, from, to);
        return placed;
    }

    @WrapOperation(method = "checkBurnOut", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean exile$catch(Level level, BlockPos to, BlockState s, int flags, Operation<Boolean> write,
            @Local(argsOnly = true) Direction face) {
        var fuel = level.getBlockState(to);
        boolean placed = write.call(level, to, s, flags);
        if (placed && level instanceof ServerLevel server) {
            FireSpread.spread(server, to.relative(face), to);
            if (s.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock
                    && (fuel.is(net.minecraft.tags.BlockTags.LOGS) || fuel.is(net.minecraft.tags.BlockTags.PLANKS)))
                FireSpread.burned(server,to);
        }
        return placed;
    }
}
