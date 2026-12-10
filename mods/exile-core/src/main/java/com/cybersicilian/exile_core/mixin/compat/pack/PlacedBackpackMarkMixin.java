package com.cybersicilian.exile_core.mixin.compat.pack;

import com.cybersicilian.exile_core.compat.pack.PlacedPacks;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A placed backpack's inventory is a container's: mark its handler for the chest rule ({@link PlacedPacks}, #2647). */
@Mixin(value = BackpackBlockEntity.class, remap = false)
abstract class PlacedBackpackMarkMixin {
    @Inject(method = "getBackpackWrapper", at = @At("RETURN"), require = 0)
    private void exile$markPlaced(CallbackInfoReturnable<IBackpackWrapper> ci) {
        IBackpackWrapper wrapper = ci.getReturnValue();
        if (wrapper != null) PlacedPacks.mark(wrapper.getInventoryHandler());
    }
}
