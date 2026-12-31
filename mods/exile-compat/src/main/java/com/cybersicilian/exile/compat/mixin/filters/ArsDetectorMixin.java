package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.hollingsworth.arsnouveau.common.block.tile.ItemDetectorTile", remap = false)
public abstract class ArsDetectorMixin {
    @Shadow public ItemStack filterStack;

    @Inject(method = "getCountForStack", at = @At("HEAD"), cancellable = true)
    private void exile$count(ItemStack candidate, CallbackInfoReturnable<Integer> result) {
        if (ItemRules.configured(filterStack))
            result.setReturnValue(ItemRules.matches(filterStack, candidate) ? candidate.getCount() : 0);
    }
}
