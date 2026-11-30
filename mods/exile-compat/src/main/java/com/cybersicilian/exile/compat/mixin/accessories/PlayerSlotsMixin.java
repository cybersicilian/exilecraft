package com.cybersicilian.exile.compat.mixin.accessories;

import com.cybersicilian.exile.compat.accessories.PlayerSlots;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accessories' per-entity slot map, cut to the pack's kinds for the player ({@link PlayerSlots}). Every reader goes
 * through {@code getSlotTypes} (the static {@code getEntitySlots} included), on both sides.
 */
@Pseudo
@Mixin(targets = "io.wispforest.accessories.data.EntitySlotLoader", remap = false)
abstract class PlayerSlotsMixin {
    @Inject(method = "getSlotTypes", at = @At("RETURN"), cancellable = true)
    private void exile$onlyThePacksSlots(boolean client, EntityType<?> type, CallbackInfoReturnable<Map<String, Object>> cir) {
        Map<String, Object> slots = cir.getReturnValue();
        Map<String, Object> kept = PlayerSlots.filter(client, type, slots);
        if (kept != slots) cir.setReturnValue(kept);
    }
}
