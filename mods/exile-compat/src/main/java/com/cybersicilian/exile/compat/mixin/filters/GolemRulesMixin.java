package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import java.util.ArrayList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.xkmc.modulargolems.content.capability.PickupFilterConfig", remap = false)
public abstract class GolemRulesMixin {
    @Shadow @Final protected ArrayList<ItemStack> filter;
    @Shadow protected boolean matchNBT;

    // allowPickup owns the outer blacklist inversion. Literal entries still honor the golem's component toggle.
    @Inject(method = "internalMatch", at = @At("HEAD"), cancellable = true)
    private void exile$pickup(ItemStack candidate, CallbackInfoReturnable<Boolean> result) {
        for (ItemStack sample : filter) {
            if (sample.isEmpty()) continue;
            if (ItemRules.configured(sample) ? ItemRules.matches(sample, candidate)
                    : matchNBT ? ItemStack.isSameItemSameComponents(candidate, sample) : ItemStack.isSameItem(candidate, sample)) {
                result.setReturnValue(true);
                return;
            }
        }
        result.setReturnValue(false);
    }
}
