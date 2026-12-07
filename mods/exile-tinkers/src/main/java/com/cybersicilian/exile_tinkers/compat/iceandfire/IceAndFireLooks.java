package com.cybersicilian.exile_tinkers.compat.iceandfire;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Ice and Fire's armour as looks (#2566; client only). A look is an Ice and Fire armour item
 * ({@code iceandfire:<item>}, its prefab set's piece, {@code prefab/Prefabs}), drawn exactly as Ice and Fire draws it:
 * through the renderer its library Uranus keeps for that item ({@code IArmorRendererBase.RENDERERS}), which picks the
 * set's own model (dragon scale fins, dragonsteel plate, troll hide, death worm chitin, sea serpent fins) and its
 * {@code textures/models/armor/<material>_layer_<n>.png}. Ice and Fire doesn't draw armour through NeoForge's client
 * item extensions, so {@code look/client/ItemModelLooks} can't; Uranus is reached by reflection, so there is no compile
 * link to either mod. A look item that isn't armour for the slot, or that Uranus has no renderer for, isn't drawn.
 */
public final class IceAndFireLooks {
    private static final String RENDERER_BASE = "com.iafenvoy.uranus.client.render.armor.IArmorRendererBase";
    private static final Map<Item, ItemStack> STAND_INS = new HashMap<>();
    /** Uranus's renderers by item, and its draw method; bound on first use. */
    private static Map<?, ?> renderers;
    private static Method render;
    private static boolean unavailable;

    private IceAndFireLooks() {
    }

    public static boolean draw(ResourceLocation look, ItemStack worn, LivingEntity entity, EquipmentSlot slot,
                               PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<LivingEntity> body,
                               float partialTick) {
        Item item = BuiltInRegistries.ITEM.get(look);
        if (!(item instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot || !bind()) {
            return false;
        }
        Object renderer = renderers.get(item);
        if (renderer == null) {
            return false;
        }
        ItemStack standIn = STAND_INS.computeIfAbsent(item, ItemStack::new);
        try {
            render.invoke(renderer, pose, buffers, entity, slot, light, standIn, body);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            unavailable = true;
            ExileTinkers.LOGGER.warn("Ice and Fire looks off: Uranus' armour renderer failed", e);
            return false;
        }
    }

    private static boolean bind() {
        if (unavailable) {
            return false;
        }
        if (render != null) {
            return true;
        }
        try {
            Class<?> base = Class.forName(RENDERER_BASE);
            renderers = (Map<?, ?>) base.getField("RENDERERS").get(null);
            render = base.getMethod("render", PoseStack.class, MultiBufferSource.class, LivingEntity.class,
                    EquipmentSlot.class, int.class, ItemStack.class, HumanoidModel.class);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            unavailable = true;
            ExileTinkers.LOGGER.warn("Ice and Fire looks off: Uranus' armour renderers not found", e);
            return false;
        }
    }
}
