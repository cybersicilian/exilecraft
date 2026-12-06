package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Husbandry (#2357): an animal that takes its breeding food has eaten today ({@link Livestock#ate}). One hook covers
 * both ways it eats: Animal Feeding Trough's SelfFeedGoal ({@code setInLove(null)}) and a hand ({@code mobInteract}).
 */
@Mixin(Animal.class)
abstract class AnimalAteMixin {
    @Inject(method = "setInLove", at = @At("HEAD"))
    private void exile$ate(Player player, CallbackInfo ci) {
        Livestock.ate((Animal) (Object) this);
    }
}
