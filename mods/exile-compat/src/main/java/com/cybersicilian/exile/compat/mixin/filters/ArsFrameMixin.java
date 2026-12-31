package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ScrollRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.hollingsworth.arsnouveau.api.item.inv.FilterSet", remap = false)
public abstract class ArsFrameMixin {
    @ModifyExpressionValue(method = "forPosition", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/decoration/ItemFrame;getItem()Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
    private static ItemStack exile$frame(ItemStack framed) {
        return ScrollRules.asScroll(framed);
    }
}
