package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FoodEffectStrip;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A food of a stripped mod ({@link FoodEffectStrip}) applies none of its eat effects: they are skipped before they
 * land, so an effect the eater already had (a potion's speed) is untouched (#660).
 */
@Mixin(LivingEntity.class)
abstract class EatEffectMixin {
    @WrapWithCondition(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;addEatEffect(Lnet/minecraft/world/food/FoodProperties;)V"))
    private boolean exile$stripEffects(LivingEntity self, FoodProperties food, Level level, ItemStack stack, FoodProperties same) {
        return !FoodEffectStrip.strips(stack);
    }
}
