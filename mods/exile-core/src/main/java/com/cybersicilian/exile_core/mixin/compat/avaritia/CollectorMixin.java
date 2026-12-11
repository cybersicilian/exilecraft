package com.cybersicilian.exile_core.mixin.compat.avaritia;

import com.cybersicilian.exile_core.compat.EndgameMachines;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Re:Avaritia's Neutron Collectors hum while they work and pay their owner's first pile
 * ({@link EndgameMachines#collectorWorking}); {@code canWork()} is asked every working tick. Named by string, vanilla
 * types only; applied with Re:Avaritia.
 */
@Pseudo
@Mixin(targets = "committee.nova.mods.avaritia.common.tile.NeutronCollectorTile", remap = false)
abstract class CollectorMixin {
    @Unique private boolean exile$paid;

    @Inject(method = "canWork()Z", at = @At("RETURN"), require = 0)
    private void exile$working(CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) exile$paid = EndgameMachines.collectorWorking((BlockEntity) (Object) this, exile$paid);
    }
}
