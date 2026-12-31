package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.behaviors.StackTransferContext;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.parts.automation.ExportBusPart;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.parts.PartPreciseExportBus", remap = false)
public abstract class PreciseExportMixin {
    @ModifyExpressionValue(method = "doBusWork", at = @At(value = "INVOKE",
            target = "Lappeng/util/ConfigInventory;getStack(I)Lappeng/api/stacks/GenericStack;"))
    private GenericStack exile$resolve(GenericStack stack, IGrid grid) {
        if (stack == null || !NetworkRules.configured(stack.what())) return stack;
        AEKey key = NetworkRules.stock(grid.getStorageService(), stack.what(), candidate -> true);
        return key == null ? null : new GenericStack(key, stack.amount());
    }

    @Inject(method = "attemptCrafting", at = @At("HEAD"), cancellable = true)
    private void exile$stockOnly(StackTransferContext context, ICraftingService service, int slot, AEKey key, long count,
                                 CallbackInfo ci) {
        if (NetworkRules.configured(((ExportBusPart) (Object) this).getConfig().getKey(slot))) ci.cancel();
    }
}
