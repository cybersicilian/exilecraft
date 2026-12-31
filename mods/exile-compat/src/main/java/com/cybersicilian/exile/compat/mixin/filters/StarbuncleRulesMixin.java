package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ScrollRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.common.entity.goal.carbuncle.StarbyTransportBehavior", remap = false)
public abstract class StarbuncleRulesMixin {
    @ModifyExpressionValue(method = "mobInteract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$teach(ItemStack held) {
        return ScrollRules.asScroll(held);
    }

    @ModifyExpressionValue(method = "canDepositItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/decoration/ItemFrame;getItem()Lnet/minecraft/world/item/ItemStack;", ordinal = 1))
    private ItemStack exile$frame(ItemStack framed) {
        return ScrollRules.asScroll(framed);
    }
}
