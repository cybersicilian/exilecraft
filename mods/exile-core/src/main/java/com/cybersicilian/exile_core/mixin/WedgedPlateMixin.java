package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(BasePressurePlateBlock.class)
abstract class WedgedPlateMixin {
    @Inject(method="entityInside",at=@At("HEAD"),cancellable=true)
    private void exile$wedged(BlockState state,Level level,BlockPos pos,Entity entity,CallbackInfo ci) {
        if(level instanceof ServerLevel l && FieldMarks.markedAt(l,pos,"wedge")) ci.cancel();
    }
}
