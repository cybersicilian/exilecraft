package com.cybersicilian.exile_core.variant.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.variant.MobTraits;
import com.cybersicilian.exile_core.variant.VariantShot;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * A variant mob's shard or bolt renderer and the overhead icon an affixed mob carries (#2182, #3373).
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VariantShotClient {
    private VariantShotClient() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(VariantShot.TYPE.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.75F, true));
    }

    @EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
    public static final class GameEvents {
        private GameEvents() {}

        @SubscribeEvent
        public static void onLivingPost(RenderLivingEvent.Post<?, ?> event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.options.hideGui) return;
            LivingEntity entity = event.getEntity();
            if (entity.isInvisible()) return;
            MobTraits.iconTrait(entity).ifPresent(trait -> {
                if (mc.player != null && entity.distanceToSqr(mc.player) > 576.0) return;
                PoseStack pose = event.getPoseStack();
                pose.pushPose();
                pose.translate(0.0F, entity.getBbHeight() + 0.5F, 0.0F);
                pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                pose.scale(0.5F, 0.5F, 0.5F);
                mc.getItemRenderer().renderStatic(new ItemStack(MobTraits.iconItem(trait)), ItemDisplayContext.FIXED,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, event.getMultiBufferSource(),
                        mc.level, entity.getId());
                pose.popPose();
            });
        }
    }
}
