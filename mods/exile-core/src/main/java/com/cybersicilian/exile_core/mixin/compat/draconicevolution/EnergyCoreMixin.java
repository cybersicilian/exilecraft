package com.cybersicilian.exile_core.mixin.compat.draconicevolution;

import com.cybersicilian.exile_core.compat.EndgameMachines;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draconic Evolution's Energy Core by hand ({@link EndgameMachines#energyCoreHand}): an empty hand lights a sound
 * core, glances at a lit one's fill, or knocks and raises DE's build guide over a broken frame. Sneaking opens DE's
 * screen. A lit core hums. Named by string, vanilla types only; applied with DE.
 */
@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore", remap = false)
abstract class EnergyCoreMixin {
    @Inject(method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$byHand(BlockState state, Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (player.isShiftKeyDown()) return;
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() != null && self.getLevel().isClientSide) {
            if (player.getMainHandItem().isEmpty()) cir.setReturnValue(InteractionResult.SUCCESS);
            return;
        }
        if (EndgameMachines.energyCoreHand(self, player)) cir.setReturnValue(InteractionResult.SUCCESS);
    }

    @Inject(method = "tick()V", at = @At("RETURN"), require = 0)
    private void exile$hum(CallbackInfo ci) {
        EndgameMachines.energyCoreTick((BlockEntity) (Object) this);
    }
}
