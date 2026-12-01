package org.thecelestialworkshop.celestisynth.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.thecelestialworkshop.celestisynth.common.capabilities.CSEntityCapabilityProvider;

/** True invisibility (Poltergeist's ward and the like) hides a living entity from everyone. */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
    public void isInvisible(CallbackInfoReturnable<Boolean> cir) {
        if (celestisynth$trulyInvisible()) cir.setReturnValue(true);
    }

    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    public void isInvisibleTo(Player pPlayer, CallbackInfoReturnable<Boolean> cir) {
        if (celestisynth$trulyInvisible()) cir.setReturnValue(true);
    }

    @Unique
    private boolean celestisynth$trulyInvisible() {
        return (Object) this instanceof LivingEntity living
                && CSEntityCapabilityProvider.get(living).map(data -> data.getTrueInvisibility() > 0).orElse(false);
    }
}
