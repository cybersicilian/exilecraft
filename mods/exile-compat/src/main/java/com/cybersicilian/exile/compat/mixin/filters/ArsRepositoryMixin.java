package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ScrollRules;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "com.hollingsworth.arsnouveau.api.item.inv.FilterSet$ListSet", remap = false)
public abstract class ArsRepositoryMixin {
    @ModifyVariable(method = "addFilterScroll", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private ItemStack exile$rule(ItemStack stack) {
        return ScrollRules.asScroll(stack);
    }
}
