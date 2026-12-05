package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.sky.LocalSky;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CelesTech's sky turns by the globe's (docs/sky.md): {@code Cielo.giro} is the one turn every CelesTech body is
 * placed by (sun, planets, catalogue stars, comets, the deep sky, solar panels, star sights), in vanilla's celestial
 * frame, which is the frame {@link Sky.View#sky} keeps. Asked for the time of day the level gives here, it answers
 * with the sky over the camera (client) or the ticked block (server). Named by string; applied only with CelesTech.
 */
@Mixin(targets = "com.crist.celestech.cielo.Cielo", remap = false)
abstract class CieloLocalSkyMixin {
    @Inject(method = "giro", at = @At("HEAD"), cancellable = true)
    private static void exile$localSky(float timeOfDay, CallbackInfoReturnable<Quaternionf> cir) {
        Sky.View v = LocalSky.hereAt(timeOfDay);
        if (v != null) cir.setReturnValue(LocalSky.quaternion(v.sky()));
    }
}
