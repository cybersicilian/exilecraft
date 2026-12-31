package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import com.cybersicilian.exile.compat.filters.ScrollRules;
import com.hollingsworth.arsnouveau.common.items.data.ItemScrollData;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemScrollData.class, remap = false)
public abstract class ScrollEntriesMixin {
    // Only runtime matching. The scribe's static contains/remove checks compare the written examples.
    @Inject(method = "containsStack", at = @At("HEAD"), cancellable = true)
    private void exile$match(ItemStack candidate, CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(ScrollRules.contains((ItemScrollData) (Object) this, candidate, ItemRules.context()));
    }
}
