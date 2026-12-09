package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.implant.CelestechImplants;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * CelesTech's implants work at the strength of the Core body part they sit in (#939): {@code EfectosImplantes.aplicar}
 * is where every implant attribute is written, so each modifier passes through {@link CelestechImplants#scaled} on its
 * way in. Core asks CelesTech to rewrite them when a part's health moves ({@link CelestechImplants#tick}). Named by
 * string, applied only with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.implantes.EfectosImplantes", remap = false)
abstract class ImplantStrengthMixin {
    @WrapOperation(method = "aplicar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/attributes/"
            + "AttributeInstance;addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"), require = 0)
    private static void exile$byBodyPart(AttributeInstance instance, AttributeModifier modifier, Operation<Void> original,
                                         @Local(argsOnly = true) Player player) {
        original.call(instance, CelestechImplants.scaled(player, modifier));
    }
}
