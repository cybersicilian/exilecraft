package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatTravel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.living.CandicornEntity", remap = false)
abstract class BarebackCandicornMixin {
    // Only the mount branch, never shearing, saddle installation, save data or drops.
    @ModifyExpressionValue(method = "mobInteract", at = @At(value = "INVOKE", ordinal = 2,
            target = "Lcom/github/alexmodguy/alexscaves/server/entity/living/CandicornEntity;isSaddled()Z"))
    private boolean exile$mount(boolean equipped, @Local(argsOnly = true) Player rider) {
        return equipped || FeatTravel.bareback((Entity) (Object) this, rider);
    }
    @ModifyExpressionValue(method = {"canJump"}, at = @At(value = "INVOKE",
            target = "Lcom/github/alexmodguy/alexscaves/server/entity/living/CandicornEntity;isSaddled()Z"))
    private boolean exile$ride(boolean equipped) {
        var mount = (Entity) (Object) this;
        return equipped || mount.getFirstPassenger() instanceof Player rider && FeatTravel.bareback(mount, rider);
    }
}
