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
@Mixin(targets = "com.aetherteam.aether.entity.passive.Moa", remap = false)
abstract class BarebackMoaMixin {
    @ModifyExpressionValue(method = {"travel", "getSpeed", "getFlyingSpeed"}, at = @At(value = "INVOKE",
            target = "Lcom/aetherteam/aether/entity/passive/Moa;isSaddled()Z"))
    private boolean exile$ride(boolean equipped) {
        var mount = (Entity) (Object) this;
        return equipped || mount.getFirstPassenger() instanceof Player rider && FeatTravel.bareback(mount, rider);
    }
}
