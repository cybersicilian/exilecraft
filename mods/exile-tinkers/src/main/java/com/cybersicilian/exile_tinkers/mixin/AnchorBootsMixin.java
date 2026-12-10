package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.modifier.AnchorBoots;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cosmonautics (26.08) asks {@code AnchorBootsItem.getWornItem(Entity)} whether the feet hold anchor boots, for its
 * zero-g pull and its "worn" check. When they hold none, Tinkers boots with the anchor modifier answer instead
 * ({@link AnchorBoots}, #2647). {@link Pseudo} by name and {@code require = 0}: Exile Tinkers doesn't compile against
 * Cosmonautics, and without it there is nothing to patch.
 */
@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.items.AnchorBootsItem", remap = false)
public abstract class AnchorBootsMixin {
    @Inject(method = "getWornItem", at = @At("RETURN"), cancellable = true, require = 0)
    private static void exile$tinkersAnchor(Entity entity, CallbackInfoReturnable<ItemStack> cir) {
        if (cir.getReturnValue().isEmpty() && entity instanceof LivingEntity living) {
            ItemStack boots = AnchorBoots.worn(living);
            if (!boots.isEmpty()) cir.setReturnValue(boots);
        }
    }
}
