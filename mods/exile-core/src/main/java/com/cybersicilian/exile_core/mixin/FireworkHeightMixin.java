package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FireworkPerks;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep vanilla collisions and explosion payload. Replace the random fuse only for an aimed display. */
@Mixin(FireworkRocketEntity.class)
abstract class FireworkHeightMixin {
    @Shadow private int life;
    @Shadow private int lifetime;

    @Inject(method="tick", at=@At("HEAD"))
    private void exile$timing(CallbackInfo ci) {
        var rocket = (FireworkRocketEntity)(Object)this;
        if (rocket.level().isClientSide() || rocket.isShotAtAngle() || life >= 80) return;
        var data = rocket.getPersistentData();
        if (!data.contains(FireworkPerks.TARGET)) return;
        double rise = data.getDouble(FireworkPerks.TARGET) - rocket.getY();
        var v = rocket.getDeltaMovement();
        // Free flight adds 0.04 before moving, then increments life and checks life > lifetime.
        if (rise <= v.y + 0.04) {
            rocket.setDeltaMovement(v.x, Math.max(0, rise) - 0.04, v.z);
            lifetime = life;
        } else lifetime = 80;
    }

    @Inject(method="explode", at=@At("HEAD"))
    private void exile$show(CallbackInfo ci) { FireworkPerks.burst((FireworkRocketEntity)(Object)this); }
}
