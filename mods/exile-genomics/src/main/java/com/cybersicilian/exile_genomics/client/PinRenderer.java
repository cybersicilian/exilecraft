package com.cybersicilian.exile_genomics.client;

import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.PinnedPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * A pinned packet stands on its post, upright and facing the plot, like a gardener's marker (docs/holders.md). The
 * packet item is drawn at half size on a short stick; the selected seed shows in its window from the item model.
 */
@EventBusSubscriber(modid = ExileGenomics.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PinRenderer implements BlockEntityRenderer<PinnedPackets.Pin> {
    private final ItemRenderer items;

    PinRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(PinnedPackets.PIN_ENTITY.get(), PinRenderer::new);
    }

    @Override
    public void render(PinnedPackets.Pin pin, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack packet = pin.packet();
        if (packet.isEmpty()) return;
        ItemStack stick = new ItemStack(net.minecraft.world.item.Items.STICK);
        pose.pushPose();
        pose.translate(0.5, 0.2, 0.5);
        pose.scale(0.5F, 0.5F, 0.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        items.renderStatic(stick, ItemDisplayContext.FIXED, light, overlay, pose, buffers, pin.getLevel(), 0);
        pose.popPose();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.scale(0.5F, 0.5F, 0.5F);
        items.renderStatic(packet, ItemDisplayContext.FIXED, light, overlay, pose, buffers, pin.getLevel(), 0);
        pose.popPose();
    }
}
