package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineHum;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oritech's machines hum to sculk while they work (#1487, {@link MachineHum#ticked}): every Oritech block entity ticks
 * through {@code NetworkedBlockEntity.tick} (its subclasses override only {@code serverTick}), so the hook sits at its
 * end once. Off a machine's beat it is one modulo; on it, the machine's own {@code isActivelyWorking()} decides. Only
 * vanilla types are named; applied with Oritech.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.api.networking.NetworkedBlockEntity", remap = false)
abstract class OritechHumMixin {
    @Inject(method = "tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lrearth/oritech/api/networking/NetworkedBlockEntity;)V",
            at = @At("RETURN"), require = 0)
    private void exile$hum(CallbackInfo ci) {
        MachineHum.ticked((BlockEntity) (Object) this);
    }
}
