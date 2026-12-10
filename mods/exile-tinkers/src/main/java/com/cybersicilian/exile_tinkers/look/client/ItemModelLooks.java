package com.cybersicilian.exile_tinkers.look.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Looks that are another mod's armour item ({@code <mod>:<item>}), drawn the way that mod draws it: through the item's
 * own client extensions ({@link IClientItemExtensions#getGenericArmorModel}), so a GeckoLib suit (Hexalia's bloomwrap,
 * silkweave, moonweave, bogshade and ghostveil, #1497) animates as it does on its own item. It needs no compile link
 * to the mod. A look item that isn't armour for the slot, or whose mod draws no model of its own, isn't drawn. The
 * texture is the one the item names for itself ({@code getArmorTexture}), else {@code <mod>:textures/armor/<item>.png};
 * Monster Expansion's armour sets (#1470) name theirs, {@code textures/models/armor/<set>_armor.png}.
 */
public final class ItemModelLooks {
    private static final Map<Item, ItemStack> STAND_INS = new HashMap<>();
    /** Each look's armour texture, built once instead of every frame (#1880). */
    private static final Map<ResourceLocation, ResourceLocation> TEXTURES = new HashMap<>();

    private ItemModelLooks() {
    }

    public static boolean draw(ResourceLocation look, ItemStack worn, LivingEntity entity, EquipmentSlot slot,
                               PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<LivingEntity> body,
                               float partialTick) {
        Item item = BuiltInRegistries.ITEM.get(look);
        if (!(item instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) {
            return false;
        }
        ItemStack standIn = STAND_INS.computeIfAbsent(item, ItemStack::new);
        Model model = IClientItemExtensions.of(standIn).getGenericArmorModel(entity, standIn, slot, body);
        if (model == body) {
            return false;
        }
        ResourceLocation texture = TEXTURES.computeIfAbsent(look, l -> texture(l, armor, standIn, entity, slot));
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light,
                OverlayTexture.NO_OVERLAY, -1);
        return true;
    }

    private static ResourceLocation texture(ResourceLocation look, ArmorItem armor, ItemStack standIn, LivingEntity entity,
                                            EquipmentSlot slot) {
        var layers = armor.getMaterial().value().layers();
        ArmorMaterial.Layer layer = layers.isEmpty() ? null : layers.get(0);
        ResourceLocation own = armor.getArmorTexture(standIn, entity, slot, layer, false);
        return own != null ? own
                : ResourceLocation.fromNamespaceAndPath(look.getNamespace(), "textures/armor/" + look.getPath() + ".png");
    }
}
