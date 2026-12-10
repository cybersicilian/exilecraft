package com.cybersicilian.exile_tinkers.look.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.look.Looks;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Draws a worn piece's look ({@link Looks#LOOK}) in place of its own model. One renderer per look namespace; the
 * armor layer ({@code mixin/client/ArmorLookLayerMixin}) asks {@link #draw} first and skips the piece's own model when
 * a renderer drew. A look with no renderer (its mod absent) leaves the piece as it is.
 */
public final class LookRenderers {
    /** Draws one worn piece as {@code look}; false when it can't (then the piece draws as itself). */
    @FunctionalInterface
    public interface LookRenderer {
        boolean draw(ResourceLocation look, ItemStack worn, LivingEntity entity, EquipmentSlot slot, PoseStack pose,
                     MultiBufferSource buffers, int light, HumanoidModel<LivingEntity> body, float partialTick);
    }

    private static final Map<String, LookRenderer> BY_NAMESPACE = new HashMap<>();

    private LookRenderers() {
    }

    public static void register(String namespace, LookRenderer renderer) {
        BY_NAMESPACE.put(namespace, renderer);
    }

    public static boolean draw(LivingEntity entity, EquipmentSlot slot, PoseStack pose, MultiBufferSource buffers,
                               int light, HumanoidModel<LivingEntity> body, float partialTick) {
        ItemStack worn = entity.getItemBySlot(slot);
        ResourceLocation look = Looks.of(worn);
        LookRenderer renderer = look == null ? null : BY_NAMESPACE.get(look.getNamespace());
        return renderer != null && renderer.draw(look, worn, entity, slot, pose, buffers, light, body, partialTick);
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        private Setup() {
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            if (ModList.get().isLoaded("immersive_armors")) {
                register("immersive_armors", com.cybersicilian.exile_tinkers.compat.immersive.ImmersiveArmorsLooks::draw);
            }
            register("hexalia", ItemModelLooks::draw);   // Hexalia's armour prefabs (#1497)
            register("monsterexpansion", ItemModelLooks::draw);   // Monster Expansion's armour prefabs (#1470)
            if (ModList.get().isLoaded("iceandfire")) {   // Ice and Fire's armour prefabs (#2496, #2566)
                register("iceandfire", com.cybersicilian.exile_tinkers.compat.iceandfire.IceAndFireLooks::draw);
            }
            com.cybersicilian.exile_core.ui.client.dusk.ItemRank.add(com.cybersicilian.exile_tinkers.bridge.ApothBridge::rank);
        }
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
    public static final class Tooltips {
        private Tooltips() {
        }

        @SubscribeEvent
        public static void onTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            ResourceLocation look = Looks.of(stack);
            if (look != null && !stack.is(Looks.TEMPLATE.get())) {
                event.getToolTip().add(Component.translatable("exile_tinkers.look.tooltip", Looks.name(look))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }
}
