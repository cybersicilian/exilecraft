package com.cybersicilian.exile_core.mixin.elytra;

import com.cybersicilian.exile_core.elytra.BackFlight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Allows the normal server flight-start checks to recognize the back slot. */
@Mixin(Player.class)
abstract class PlayerBackFlightMixin {
    @WrapOperation(method = "tryToStartFallFlying()Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$backFlight(Player player, EquipmentSlot slot, Operation<ItemStack> original) {
        ItemStack equipped = original.call(player, slot);
        return slot == EquipmentSlot.CHEST ? BackFlight.flier(player, equipped) : equipped;
    }
}
