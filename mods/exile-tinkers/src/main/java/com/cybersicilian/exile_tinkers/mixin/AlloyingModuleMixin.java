package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.alloy.AlloyCrucible;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.module.alloying.MultiAlloyingModule;
import slimeknights.tconstruct.smeltery.block.entity.module.alloying.SingleAlloyingModule;

/**
 * The smeltery's alloy step (MultiAlloyingModule) and the alloyer's (SingleAlloyingModule) run only with the Keeper's
 * Crucible built in or beside ({@link AlloyCrucible}, #930). The smeltery calls doAlloy without asking canAlloy, so
 * both are held.
 */
@Mixin(value = {MultiAlloyingModule.class, SingleAlloyingModule.class}, remap = false)
abstract class AlloyingModuleMixin {
    @Shadow(remap = false)
    @Final
    private MantleBlockEntity parent;

    @Inject(method = "canAlloy", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_tinkers$needsCrucible(CallbackInfoReturnable<Boolean> cir) {
        if (!AlloyCrucible.present(parent)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doAlloy", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_tinkers$alloysOnlyWithCrucible(CallbackInfo ci) {
        if (!AlloyCrucible.present(parent)) {
            ci.cancel();
        }
    }
}
