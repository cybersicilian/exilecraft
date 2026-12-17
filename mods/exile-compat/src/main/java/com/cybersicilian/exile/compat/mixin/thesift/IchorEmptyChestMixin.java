package com.cybersicilian.exile.compat.mixin.thesift;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Sift asks every living thing for its Soul Absorption level twice a tick, through two registry lookups and the
 * enchantment event (2.1% of the server thread, 17 Dec 2026). With nothing on the chest the level is 0, so
 * it is answered before the lookups.
 */
@Pseudo
@Mixin(targets = "mielon.thesift.enchantment.SoulAbsorption", remap = false)
public abstract class IchorEmptyChestMixin {
    @Inject(method = "level", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void exile_compat$bareChest(LivingEntity entity, CallbackInfoReturnable<Integer> cir) {
        if (entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) cir.setReturnValue(0);
    }
}
