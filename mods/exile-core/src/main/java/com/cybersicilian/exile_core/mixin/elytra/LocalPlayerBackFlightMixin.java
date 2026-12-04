package com.cybersicilian.exile_core.mixin.elytra;

import com.cybersicilian.exile_core.elytra.BackFlight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets jump-to-glide send vanilla's start packet when the flier is worn on the back. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerBackFlightMixin {
    @WrapOperation(method = "aiStep()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$backFlight(LocalPlayer player, EquipmentSlot slot, Operation<ItemStack> original) {
        ItemStack equipped = original.call(player, slot);
        return slot == EquipmentSlot.CHEST ? BackFlight.flier(player, equipped) : equipped;
    }
}
