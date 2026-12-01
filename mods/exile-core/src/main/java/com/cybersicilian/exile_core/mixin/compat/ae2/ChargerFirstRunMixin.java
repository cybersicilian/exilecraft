package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.blockentity.misc.ChargerBlockEntity;
import appeng.blockentity.misc.ChargerRecipes;
import com.cybersicilian.exile_core.compat.MachineRuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AE2's charger pays its owner's first run of each recipe (#81): just before the charged item replaces its input, the
 * input still names the recipe ({@link MachineRuns}). AE2 19.2; applied only with AE2 ({@code CompatMixinPlugin});
 * {@code require = 0} so an AE2 update loses the pay, not the game.
 */
@Mixin(value = ChargerBlockEntity.class, remap = false)
abstract class ChargerFirstRunMixin {
    @Inject(method = "doWork", require = 0, at = @At(value = "INVOKE",
            target = "Lappeng/util/inv/AppEngInternalInventory;setItemDirect(ILnet/minecraft/world/item/ItemStack;)V"))
    private void exile$firstRun(int ticksSinceLastCall, CallbackInfo ci) {
        ChargerBlockEntity self = (ChargerBlockEntity) (Object) this;
        if (self.getLevel() == null) return;
        MachineRuns.ran(self, ChargerRecipes.findRecipe(self.getLevel(), self.getInternalInventory().getStackInSlot(0)));
    }
}
