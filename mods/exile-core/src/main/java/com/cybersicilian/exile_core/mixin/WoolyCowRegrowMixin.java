package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Husbandry (#2357, #2461): Meadow's highland cattle regrow their wool by grazing only on a day they ate, as
 * {@link SheepRegrowMixin} does for sheep. Unfed, the shorn state stays as it is (a calf still grows). Pseudo and
 * {@code require = 0}: skipped without Meadow.
 */
@Pseudo
@Mixin(targets = "net.satisfy.meadow.core.entity.WoolyCowEntity")
abstract class WoolyCowRegrowMixin extends Animal {
    private WoolyCowRegrowMixin(EntityType<? extends Animal> type, Level level) { super(type, level); }

    @Shadow public abstract boolean isSheared();

    @ModifyArg(method = "ate", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/satisfy/meadow/core/entity/WoolyCowEntity;setSheared(Z)V"))
    private boolean exile$regrowOnlyFed(boolean sheared) {
        return sheared || Livestock.fed(this) ? sheared : isSheared();
    }
}
