package com.cybersicilian.exile.compat.mixin.undergarden;

import com.cybersicilian.exile.compat.undergarden.DenizenSpears;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Denizen's throw goal runs while it holds anything in {@code #exile_compat:denizen_spears} (see DenizenSpears). */
@Mixin(targets = "quek.undergarden.entity.monster.denizen.DenizenSpearAttackGoal", remap = false)
abstract class DenizenSpearGoalMixin {
    @WrapOperation(method = "canUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/core/Holder;)Z"))
    private boolean exile_compat$anyDenizenSpear(ItemStack held, Holder<Item> spear, Operation<Boolean> original) {
        return original.call(held, spear) || held.is(DenizenSpears.TAG);
    }
}
