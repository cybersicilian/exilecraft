package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Hopperhocks and Rannuncarpuses share this frame test. Botania still owns inversion and mana comparisons. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.block.block_entity.flower.functional.HopperhockBlockEntity", remap = false)
public abstract class FlowerRulesMixin {
    @WrapOperation(method = "canAcceptItem", at = @At(value = "INVOKE",
            target = "Lvazkii/botania/common/helper/DataComponentHelper;matchTagAndManaFullness(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean exile$frame(ItemStack candidate, ItemStack sample, Operation<Boolean> nativeMatch) {
        return ItemRules.configured(sample) ? ItemRules.matches(sample, candidate) : nativeMatch.call(candidate, sample);
    }
}
