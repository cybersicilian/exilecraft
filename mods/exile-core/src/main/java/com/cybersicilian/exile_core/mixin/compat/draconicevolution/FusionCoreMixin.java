package com.cybersicilian.exile_core.mixin.compat.draconicevolution;

import com.cybersicilian.exile_core.compat.EndgameMachines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draconic Evolution's Fusion Crafting Core worked by hand ({@link EndgameMachines#fusionHand}): lay the catalyst,
 * start, glance, take the product; sneaking opens DE's screen for what the hand can't reach. Its status line becomes
 * the knock's reason; a clean-room product fuses only in one; a finished fusion pays its first run; it hums while it
 * works. Named by string, vanilla types only; applied with DE ({@code CompatMixinPlugin}).
 */
@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore", remap = false)
abstract class FusionCoreMixin {
    @Unique private String exile$status;

    @Inject(method = "setFusionStatus(DLnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), require = 0)
    private void exile$keepStatus(double progress, Component status, CallbackInfo ci) {
        if (status != null && status.getContents() instanceof TranslatableContents t) exile$status = t.getKey();
    }

    @Inject(method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$byHand(BlockState state, Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (player.isShiftKeyDown()) return;
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() != null && self.getLevel().isClientSide) { cir.setReturnValue(InteractionResult.SUCCESS); return; }
        if (EndgameMachines.fusionHand(self, player, exile$status)) cir.setReturnValue(InteractionResult.SUCCESS);
    }

    @Inject(method = "startCraft()V", at = @At("RETURN"), require = 0)
    private void exile$cleanRoom(CallbackInfo ci) {
        EndgameMachines.fusionStarted((BlockEntity) (Object) this);
    }

    @Inject(method = "completeCraft()V", at = @At("HEAD"), require = 0)
    private void exile$firstRun(CallbackInfo ci) {
        EndgameMachines.fusionDone((BlockEntity) (Object) this);
    }

    @Inject(method = "tick()V", at = @At("RETURN"), require = 0)
    private void exile$hum(CallbackInfo ci) {
        EndgameMachines.fusionTick((BlockEntity) (Object) this);
    }
}
