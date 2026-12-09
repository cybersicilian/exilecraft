package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sneaking's Soft Feet (#2421): a sneaking player with the perk sets off no pressure plate or tripwire. Both ask
 * {@link Entity#isIgnoringBlockTriggers} before they count what stands on them.
 */
@Mixin(Entity.class)
public abstract class SoftFeetMixin {
    @Inject(method = "isIgnoringBlockTriggers", at = @At("HEAD"), cancellable = true)
    private void exile$softFeet(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer p && p.isShiftKeyDown() && ExileSkills.has(p, "sneaking.soft_feet")) cir.setReturnValue(true);
    }
}
