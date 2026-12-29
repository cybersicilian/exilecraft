package com.cybersicilian.exile_core.mixin.compat.hybrid_birds;

import com.cybersicilian.exile_core.food.husbandry.EggClock;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = {
        "dev.hybridlabs.skies.entity.skies.GooseEntity",
        "dev.hybridlabs.skies.entity.skies.GuineaFowlEntity",
        "dev.hybridlabs.skies.entity.skies.TurkeyEntity"
}, remap = false)
abstract class PoultryLayMixin implements EggClock {
    @Shadow(remap = false) private int eggLayTime;

    @Override public int exile$ticksToEgg() { return eggLayTime; }
    @Override public void exile$ticksToEgg(int ticks) { eggLayTime = ticks; }

    // Roll only the missed egg forward. Keep movement, growth and other species-specific work running.
    @Inject(method = "aiStep", at = @At("HEAD"), require = 1)
    private void exile$skipHungryEgg(CallbackInfo ci) {
        if (eggLayTime > 1) return;
        Animal bird = (Animal) (Object) this;
        if (!bird.level().isClientSide() && !bird.isBaby() && !Livestock.mayNest(bird))
            eggLayTime = 6001 + bird.getRandom().nextInt(6000);
    }
}
