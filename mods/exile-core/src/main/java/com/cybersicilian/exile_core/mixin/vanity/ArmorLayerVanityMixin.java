package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.Vanity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Armour drawn on a player is their vanity item in that place, when they have one. NeoForge splits
 * {@code renderArmorPiece}: vanilla's six-argument form only forwards to its own overload with six more floats, which
 * is the one that reads the worn item, so the target names that overload in full (a bare name picks the first
 * match, which never calls {@code getItemBySlot}, and the client crashed at startup: #519).
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorLayerVanityMixin {
    @ModifyExpressionValue(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$vanity(ItemStack worn, @Local(argsOnly = true) LivingEntity entity, @Local(argsOnly = true) EquipmentSlot slot) {
        return entity instanceof Player p ? Vanity.shown(p, slot, worn) : worn;
    }
}
