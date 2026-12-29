package com.cybersicilian.exile_core.mixin.compat.farm_and_charm;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.satisfy.farm_and_charm.core.util.SaturationTracker", remap = false)
abstract class HandFeedingMixin {
    // During breeding cooldown Farm & Charm can accept another meal without calling setInLove.
    // Only mark it after its item, age, saturation and server checks succeeded.
    @Inject(method = "tryFeed", at = @At(value = "INVOKE",
            target = "Lnet/satisfy/farm_and_charm/core/util/SaturationTracker;scheduleNextDecay(Lnet/minecraft/world/entity/animal/Animal;J)V"),
            require = 1)
    private void exile$ate(Animal animal, Player player, InteractionHand hand, CallbackInfo ci) {
        Livestock.ate(animal);
    }
}
