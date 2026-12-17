package com.cybersicilian.exile_core.food.client;

import java.util.List;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.client.Moving;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import com.cybersicilian.exile_core.part.client.Arrivals;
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
 * so the crock shows at a glance what it holds before the lid goes on. The lid is a part of its own: it comes
 * down with a small bounce and lifts away when the batch is taken, and nothing is drawn under it. Also the pickled food's tooltip line. The mouth matches {@code models/block/pickling_crock_open.json}.
 */
public final class PicklingCrockRenderer implements BlockEntityRenderer<PicklingCrockBlockEntity> {
    private static final float MOUTH_Y = 11.1f / 16f, SCALE = 0.25f;
    /** Down onto the rim, a little up off it again, and home; off, it rises and is put by. */
    private static final Moving.Drive DOWN = Moving.Drive.swing(0.5f).through(s -> 1 - Math.abs(1 - s)), OFF = Moving.Drive.ease(6);
    private static final List<Moving> LID = List.of(Moving.of(ExileCore.MODID, "pickling_crock", "lid", PicklingCrockBlockEntity.LID,
            (be, p, now) -> be.want(p) > 0 ? DOWN.at(be, p, now) : OFF.at(be, p, now), Moving.Motion.raise(5, 0).unlessNone()));
    private final ItemRenderer items;

    private PicklingCrockRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    /** The renderer and the tooltip line; PickleRegistry calls this on the client. */
    public static void init(IEventBus modBus) {
        PartRenderer.load(modBus, LID);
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
        if (level == null) return;
        PartRenderer.moving(be, LID, partialTick, pose, buffers, light);
        float t = level.getGameTime() + partialTick;
        Arrivals.Seat seat = Arrivals.seats(be, 1, t).at(0, be.food());
        if (seat.empty() || be.getBlockState().getValue(PicklingCrockBlock.SEALED)) return;
        pose.pushPose();
        pose.translate(0.5f, MOUTH_Y + seat.above() + 0.01f * (float) Math.sin(t / 20f), 0.5f);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.mulPose(Axis.ZP.rotationDegrees(be.getBlockPos().hashCode() % 360));
        float scale = SCALE * seat.size();
        pose.scale(scale, scale, scale);
        items.renderStatic(seat.stack(), ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, (int) be.getBlockPos().asLong());
        pose.popPose();
    }
}
