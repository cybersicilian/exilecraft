package com.cybersicilian.exile_core.mixin.compat.avaritia;

import com.cybersicilian.exile_core.compat.EndgameMachines;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Re:Avaritia's Neutronium Compressor: its first singularity pays its owner's first run
 * ({@link EndgameMachines#compressorMade}); {@code updateResult} is where a finished batch lands. Named by string,
 * vanilla types only; applied with Re:Avaritia.
 */
@Pseudo
@Mixin(targets = "committee.nova.mods.avaritia.common.tile.NeutronCompressorTile", remap = false)
abstract class CompressorMixin {
    @Inject(method = "updateResult(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), require = 0)
    private void exile$made(ItemStack result, CallbackInfo ci) {
        EndgameMachines.compressorMade((BlockEntity) (Object) this);
    }
}
