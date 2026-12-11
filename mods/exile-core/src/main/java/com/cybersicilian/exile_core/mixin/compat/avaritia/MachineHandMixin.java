package com.cybersicilian.exile_core.mixin.compat.avaritia;

import com.cybersicilian.exile_core.compat.EndgameMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Re:Avaritia's compressor and collectors answer an empty hand with a glance instead of a screen
 * ({@link EndgameMachines#compressorHand}, {@link EndgameMachines#collectorHand}); sneaking opens the screen (side
 * config, the recipe lock). Both blocks override {@code useWithoutItem}. Named by string; applied with Re:Avaritia.
 */
@Pseudo
@Mixin(targets = {"committee.nova.mods.avaritia.common.block.compressor.NeutronCompressorBlock",
        "committee.nova.mods.avaritia.common.block.collector.NeutronCollectorBlock"}, remap = false)
abstract class MachineHandMixin {
    @Inject(method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$glance(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                              CallbackInfoReturnable<InteractionResult> cir) {
        if (player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return;
        if (level.isClientSide) { cir.setReturnValue(InteractionResult.SUCCESS); return; }
        BlockEntity tile = level.getBlockEntity(pos);
        boolean compressor = ((Block) (Object) this).getClass().getSimpleName().contains("Compressor");
        if (compressor ? EndgameMachines.compressorHand(tile, player) : EndgameMachines.collectorHand(tile, player)) {
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
