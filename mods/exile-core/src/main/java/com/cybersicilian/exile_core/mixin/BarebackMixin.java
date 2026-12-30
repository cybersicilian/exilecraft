package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatTravel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(net.minecraft.world.entity.animal.horse.AbstractHorse.class)
abstract class BarebackMixin {
    @ModifyExpressionValue(method = {"isImmobile", "onPlayerJump", "canJump", "getControllingPassenger"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/horse/AbstractHorse;isSaddled()Z"))
    private boolean exile$ride(boolean equipped) {
        var mount = (Entity) (Object) this;
        return equipped || mount.getFirstPassenger() instanceof Player rider && FeatTravel.bareback(mount, rider);
    }
}
