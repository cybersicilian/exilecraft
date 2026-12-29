package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FoodBites;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hybrid Birds removes the block after its tenth bite. */
@Pseudo
@Mixin(targets = "dev.hybridlabs.skies.block.TurduckenBlock$Companion")
abstract class TurduckenBiteMixin {
    @Inject(method = "tryEat", at = @At("RETURN"), require = 0)
    private void exile$bite(LevelAccessor level, BlockPos pos, BlockState state, Player player,
                            CallbackInfoReturnable<InteractionResult> cir) {
        if (player instanceof ServerPlayer sp && cir.getReturnValue().consumesAction()) {
            FoodBites.bite(sp, state);
        }
    }
}
