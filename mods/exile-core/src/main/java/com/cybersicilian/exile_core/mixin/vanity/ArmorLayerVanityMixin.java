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
 * Armour drawn on a player is their vanity item in that place, when they have one. NeoForge 21.1 has two
 * {@code renderArmorPiece} overloads: vanilla's six-argument one only forwards to NeoForge's twelve-argument one (six
 * extra floats), which is the one that calls {@code getItemBySlot}. A bare method name picks the first and finds no
 * target, which crashes the client at startup (#519), so the descriptor is named in full.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorLayerVanityMixin {
    @ModifyExpressionValue(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$vanity(ItemStack worn, @Local(argsOnly = true) LivingEntity entity, @Local(argsOnly = true) EquipmentSlot slot) {
        return entity instanceof Player p ? Vanity.shown(p, slot, worn) : worn;
    }
}
