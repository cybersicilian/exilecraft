package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ScrollRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Teach the jar the same predicate as an Ars destination without replacing the allay's held item. */
@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.common.mob_jar.AllayBehavior", remap = false)
public abstract class AllayJarMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/allay/Allay;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$sample(ItemStack held) {
        return ScrollRules.asScroll(held);
    }
}
