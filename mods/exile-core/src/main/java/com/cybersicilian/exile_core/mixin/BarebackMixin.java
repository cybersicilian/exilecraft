package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
@Mixin(AbstractHorse.class)
public abstract class BarebackMixin {
    @Inject(method = "isSaddled", at = @At("RETURN"), cancellable = true)
    private void exile$bareback(CallbackInfoReturnable<Boolean> result) {
        AbstractHorse horse = (AbstractHorse) (Object) this;
        if (!result.getReturnValue() && horse.isTamed() && horse.getFirstPassenger() instanceof Player p
                && Characters.has(p, "bareback"))
            result.setReturnValue(true);
    }
}
