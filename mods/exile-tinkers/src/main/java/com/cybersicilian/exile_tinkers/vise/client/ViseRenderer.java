package com.cybersicilian.exile_tinkers.vise.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vise.Vise;
import com.cybersicilian.exile_tinkers.vise.ViseBlock;
import com.cybersicilian.exile_tinkers.vise.ViseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Draws what the vise holds: the clamped item lying in the jaws, along them, and a laid fitting resting on top of it
 * at the jaws' centre, smaller, until the hammer seats it.
 */
public class ViseRenderer implements BlockEntityRenderer<ViseBlockEntity> {
    public ViseRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ViseBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ItemStack clamped = entity.clamped();
        if (clamped.isEmpty() || entity.getLevel() == null) {
            return;
        }
        Direction facing = entity.getBlockState().getValue(ViseBlock.FACING);
        var items = Minecraft.getInstance().getItemRenderer();
        pose.pushPose();
        pose.translate(0.5, 0.68, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(0.8F, 0.8F, 0.8F);
        items.renderStatic(clamped, ItemDisplayContext.FIXED, light, overlay, pose, buffers, entity.getLevel(), 0);
        pose.popPose();
        ItemStack laid = entity.laid();
        if (!laid.isEmpty()) {
            pose.translate(0.0, 0.06, 0.0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.35F, 0.35F, 0.35F);
            items.renderStatic(laid, ItemDisplayContext.FIXED, light, overlay, pose, buffers, entity.getLevel(), 0);
        }
        pose.popPose();
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Vise.VISE_ENTITY.get(), ViseRenderer::new);
        }
    }
}
