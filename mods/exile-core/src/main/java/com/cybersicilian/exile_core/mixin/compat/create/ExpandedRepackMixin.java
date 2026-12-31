package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.AssemblyOrders;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.repackager.PackageRepackageHelper;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The original repacker debits every cell but only puts the first nine cells in the outgoing box. */
@Mixin(value = PackageRepackageHelper.class, remap = false)
abstract class ExpandedRepackMixin {
    @Inject(method = "repackBasedOnRecipes", at = @At("HEAD"), cancellable = true)
    private void exile$pack(InventorySummary stock, PackageOrderWithCrafts order, String address, RandomSource random,
                            CallbackInfoReturnable<List<BigItemStack>> cir) {
        if (order.orderedCrafts().stream().anyMatch(c -> c.pattern().stacks().size() != 9))
            cir.setReturnValue(AssemblyOrders.repack(stock, order, random));
    }
}
