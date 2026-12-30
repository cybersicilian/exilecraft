package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FirePerks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Contact increments the ignition counter before damage modifiers are evaluated. */
@Mixin(BaseFireBlock.class)
abstract class FireWalkMixin {
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void exile$walkOverFire(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (entity instanceof ServerPlayer p && ExileSkills.has(p,FirePerks.FIRE_WALK)) ci.cancel();
    }
}
