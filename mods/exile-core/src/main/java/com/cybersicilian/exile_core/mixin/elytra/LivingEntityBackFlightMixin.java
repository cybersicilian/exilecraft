package com.cybersicilian.exile_core.mixin.elytra;

import com.cybersicilian.exile_core.elytra.BackFlight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps flight validation and NeoForge's durability tick on the same live equipment stack. */
@Mixin(LivingEntity.class)
abstract class LivingEntityBackFlightMixin {
    @WrapOperation(method = "updateFallFlying()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$backFlight(LivingEntity entity, EquipmentSlot slot, Operation<ItemStack> original) {
        ItemStack equipped = original.call(entity, slot);
        return slot == EquipmentSlot.CHEST ? BackFlight.flier(entity, equipped) : equipped;
    }
}
