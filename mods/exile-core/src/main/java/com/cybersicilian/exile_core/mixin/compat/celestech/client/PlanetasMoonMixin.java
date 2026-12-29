package com.cybersicilian.exile_core.mixin.compat.celestech.client;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * CelesTech's detailed moon stands where the globe's moon is (docs/sky.md), not opposite the sun, and its lit limb
 * turns toward the real sun. Its sky turn already comes from {@code CieloLocalSkyMixin}. Client only.
 */
@Mixin(targets = "com.crist.celestech.cliente.cielo.Planetas", remap = false)
abstract class PlanetasMoonMixin {
    @WrapOperation(method = "direccion(IJF)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 exile$moonSighted(Vec3 sun, double k, Operation<Vec3> scale, @Local(argsOnly = true) float timeOfDay) {
        Sky.View v = LocalSky.hereAt(timeOfDay);
        return v == null ? scale.call(sun, k) : vec(v.moon());
    }

    @WrapOperation(method = "dibujarLuna",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
    private static Vec3 exile$moonDrawn(Vec3 sun, double k, Operation<Vec3> scale) {
        if (com.cybersicilian.exile_core.sky.client.ClientSky.moonHidden.getAsBoolean()) return new Vec3(0,-100,0);
        Sky.View v = LocalSky.here();
        return v == null ? scale.call(sun, k) : vec(v.moon());
    }

    @WrapOperation(method = "dibujarLuna",
            at = @At(value = "INVOKE", target = "Lcom/crist/celestech/cliente/cielo/Planetas;giroHaciaElSol(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)F"))
    private static float exile$litTowardTheSun(Vec3 moon, Vec3 towardSun, Operation<Float> turn) {
        Sky.View v = LocalSky.here();
        return turn.call(moon, v == null ? towardSun : vec(v.sun()));
    }

    private static Vec3 vec(Dir d) {
        return new Vec3(d.x(), d.y(), d.z());
    }
}
