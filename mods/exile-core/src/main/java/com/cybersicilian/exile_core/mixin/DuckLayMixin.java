package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.husbandry.EggClock;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Husbandry (#2357, #2461): Duckling's ducks lay only on a day they ate, as {@link ChickenLayMixin} does for hens: an
 * unfed duck skips the egg and waits a fresh laying interval. Laying is the last branch of its {@code aiStep}, so
 * cancelling at its egg sound skips only the egg. Pseudo and {@code require = 0}: skipped without Duckling.
 */
@Pseudo
@Mixin(targets = "tech.thatgravyboat.duckling.common.entity.DuckEntity")
abstract class DuckLayMixin extends TamableAnimal implements EggClock {
    private DuckLayMixin(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); }

    @Shadow public int eggLayTime;

    @Override public int exile$ticksToEgg() { return eggLayTime; }
    @Override public void exile$ticksToEgg(int ticks) { eggLayTime = ticks; }

    @Inject(method = "aiStep", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Ltech/thatgravyboat/duckling/common/entity/DuckEntity;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
    private void exile$layOnlyFed(CallbackInfo ci) {
        if (Livestock.fed(this)) return;
        eggLayTime = getRandom().nextInt(6000) + 6000;
        ci.cancel();
    }
}
