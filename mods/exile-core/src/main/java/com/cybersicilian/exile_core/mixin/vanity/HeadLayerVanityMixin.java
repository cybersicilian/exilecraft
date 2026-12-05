package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Heads, pumpkins and blocks worn as a hat follow the vanity head place too; clothes there are drawn by their own layer. */
@Mixin(CustomHeadLayer.class)
public abstract class HeadLayerVanityMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$vanityHead(ItemStack worn, @Local(argsOnly = true) LivingEntity entity) {
        ItemStack shown = entity instanceof Player p ? Vanity.shown(p, EquipmentSlot.HEAD, worn) : worn;
        return shown.getItem() instanceof ClothesItem ? ItemStack.EMPTY : shown;
    }
}
