package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile_core.food.pickle.PickleRegistry;
import com.cybersicilian.exile_core.food.pickle.PicklingCrockBlock;
import com.cybersicilian.exile_core.food.pickle.PicklingCrockBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The batch in an open pickling crock (#980): the produce lies in the brine at the crock's mouth, bobbing a little,
 * so the crock shows at a glance what it holds before the lid goes on. Under the lid nothing is drawn (the model's lid
 * covers it). Also the pickled food's tooltip line. The mouth matches {@code models/block/pickling_crock_open.json}.
 */
public final class PicklingCrockRenderer implements BlockEntityRenderer<PicklingCrockBlockEntity> {
    private static final float MOUTH_Y = 11.1f / 16f, SCALE = 0.25f;
    private final ItemRenderer items;

    private PicklingCrockRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    /** The renderer and the tooltip line; PickleRegistry calls this on the client. */
    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
                e -> e.registerBlockEntityRenderer(PickleRegistry.PICKLING_CROCK_BE.get(), PicklingCrockRenderer::new));
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, PicklingCrockRenderer::tooltip);
    }

    private static void tooltip(ItemTooltipEvent e) {
        if (e.getItemStack().has(PickleRegistry.PICKLED.get())) {
            e.getToolTip().add(Component.translatable("exile_core.food.pickled").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void render(PicklingCrockBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        ItemStack food = be.food();
        if (level == null || food.isEmpty() || be.getBlockState().getValue(PicklingCrockBlock.SEALED)) return;
        float t = level.getGameTime() + partialTick;
        pose.pushPose();
        pose.translate(0.5f, MOUTH_Y + 0.01f * (float) Math.sin(t / 20f), 0.5f);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.mulPose(Axis.ZP.rotationDegrees(be.getBlockPos().hashCode() % 360));
        pose.scale(SCALE, SCALE, SCALE);
        items.renderStatic(food, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, (int) be.getBlockPos().asLong());
        pose.popPose();
    }
}
