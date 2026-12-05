package com.cybersicilian.exile_core.mixin.elytra;

import com.cybersicilian.exile_core.accessory.ArmorSlots;
import com.cybersicilian.exile_core.character.BareBody;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla's armour slots take armour only ({@link ArmorSlots}): a pack (the elytra among them) goes on the back, an
 * accessory (Create's goggles) in the pool, placed or shift-clicked. A body the piece doesn't fit ({@link BareBody})
 * takes nothing.
 */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
abstract class ArmorSlotElytraMixin {
    @Shadow @Final private LivingEntity owner;
    @Shadow @Final private EquipmentSlot slot;

    @Inject(method = "mayPlace(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$backOnly(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (slot.isArmor() && (!ArmorSlots.accepts(stack) || owner instanceof Player p && BareBody.refuses(p, slot))) cir.setReturnValue(false);
    }
}
