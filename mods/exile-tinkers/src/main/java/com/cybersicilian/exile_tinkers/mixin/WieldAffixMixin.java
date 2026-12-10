package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_core.combat.Wielding;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixInstance;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.Collections;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An underskilled wielder's Apotheosis affixes are inert (#2945): {@link AffixHelper#getAffixes(ItemStack)}, which
 * every affix effect, attribute and {@code streamAffixes} reads, answers none for a stack whose effects
 * {@link Wielding#effectsOff} says are off, and a shot from it carries no affixes to its arrow. The client's copies are
 * never in that set, so the tooltip still lists the affixes the item has.
 */
@Mixin(value = AffixHelper.class, remap = false)
abstract class WieldAffixMixin {
    @Inject(method = "getAffixes(Lnet/minecraft/world/item/ItemStack;)Ljava/util/Map;", at = @At("HEAD"), cancellable = true)
    private static void exile_tinkers$inertWhenUnderskilled(ItemStack stack,
                                                            CallbackInfoReturnable<Map<DynamicHolder<Affix>, AffixInstance>> cir) {
        if (Wielding.effectsOff(stack)) cir.setReturnValue(Collections.emptyMap());
    }

    @Inject(method = "copyToProjectile", at = @At("HEAD"), cancellable = true)
    private static void exile_tinkers$noAffixedShots(ItemStack stack, Entity projectile, CallbackInfo ci) {
        if (Wielding.effectsOff(stack)) ci.cancel();
    }
}
