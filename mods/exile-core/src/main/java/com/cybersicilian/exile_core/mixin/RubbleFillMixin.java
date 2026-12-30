package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.BuiltWork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FallingBlock.class)
abstract class RubbleFillMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void exile$hold(BlockState s,ServerLevel level,BlockPos pos,RandomSource random,CallbackInfo ci) {
        if(s.is(Blocks.GRAVEL) && BuiltWork.core(level,pos))ci.cancel();
    }
}
