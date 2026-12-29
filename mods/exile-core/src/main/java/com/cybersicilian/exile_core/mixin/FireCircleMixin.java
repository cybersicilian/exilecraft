package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.world.level.block.FireBlock.class)
public abstract class FireCircleMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$circle(net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
            net.minecraft.util.RandomSource random, CallbackInfo ci) {
        if (com.cybersicilian.exile_core.skills.FieldMarks.markedAt(level, pos, "circle")
                || com.cybersicilian.exile_core.skills.FieldMarks.markedAt(level, pos.below(), "circle")) {
            level.scheduleTick(pos, state.getBlock(), 30);
            ci.cancel();
        }
    }
}
