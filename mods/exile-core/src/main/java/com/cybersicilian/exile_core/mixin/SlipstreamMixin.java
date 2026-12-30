package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.GlidePerks;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Skip only the wear charged by flight, before Unbreaking and breakage, preserving normal glide events. */
@Mixin(ElytraItem.class)
abstract class SlipstreamMixin {
    @WrapWithCondition(method = "elytraFlightTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private boolean exile$flightCost(ItemStack wings, int amount, LivingEntity wearer, EquipmentSlot slot) {
        return !(wearer instanceof ServerPlayer player && GlidePerks.drafting(player));
    }
}
