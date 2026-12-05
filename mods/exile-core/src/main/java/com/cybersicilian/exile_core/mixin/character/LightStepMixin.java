package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pressure plates and tripwires don't feel a light step ({@link BoonVerbs#LIGHT_STEP}). */
@Mixin(Entity.class)
abstract class LightStepMixin {
    @ModifyReturnValue(method = "isIgnoringBlockTriggers", at = @At("RETURN"))
    private boolean exile$lightStep(boolean ignoring) {
        return ignoring || (Object) this instanceof Player p && Characters.has(p, BoonVerbs.LIGHT_STEP);
    }
}
