package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.entity.animal.Sheep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Husbandry (#2357): a sheep regrows its wool by grazing only on a day it ate (trough or hand). Unfed, it still grazes
 * (the grass goes, a lamb still grows) but stays shorn. Gating regrowth rather than shearing keeps every shear (hand,
 * dispenser, Create) as vanilla and never shows wool that cannot be taken.
 */
@Mixin(Sheep.class)
abstract class SheepRegrowMixin {
    @WrapWithCondition(method = "ate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/Sheep;setSheared(Z)V"))
    private boolean exile$regrowOnlyFed(Sheep sheep, boolean sheared) {
        return sheared || Livestock.fed(sheep);
    }
}
