package com.cybersicilian.exile_core.mixin.compat.draconicevolution.client;

import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DE's crystal particles require a ClientLevel; Ponder's display world is not one (#3717). */
@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase", remap = false)
abstract class CrystalPonderMixin {
    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true)
    private void exile$skipVirtualCrystalTick(CallbackInfo ci) {
        if (((BlockEntity) (Object) this).getLevel() instanceof PonderLevel) ci.cancel();
    }
}
