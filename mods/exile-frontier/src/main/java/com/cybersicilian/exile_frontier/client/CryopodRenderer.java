package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.CryopodBlock;
import com.cybersicilian.exile_frontier.foundry.CryopodBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a cryopod's moving parts: the glass door, which swings open on its hinge when the pod unseals, and the
 * panel over the door, which shows the last sleeper's Iteration in Resonance blue.
 */
public class CryopodRenderer implements BlockEntityRenderer<CryopodBlockEntity> {
    public static final ModelResourceLocation DOOR =
            ModelResourceLocation.standalone(ExileFrontier.id("block/cryopod_door"));
    /** Ticks the door takes to swing open, and how far it swings. */
    static final float SWING_TICKS = 18.0F;
    static final float SWING_DEGREES = 105.0F;
    static final int PANEL_COLOUR = 0x9FD8FF;

    private final Font font;

    public CryopodRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(CryopodBlockEntity pod, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = pod.getBlockState();
        if (!(state.getBlock() instanceof CryopodBlock)) {
            return;
        }
        Direction facing = state.getValue(CryopodBlock.FACING);
        float yRot = (facing.toYRot() + 180.0F) % 360.0F; // north = 0, as the block model is turned
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-yRot));
        pose.translate(-0.5, 0.0, -0.5);

        renderDoor(pod, state, partialTick, pose, buffers, light);
        renderPanel(pod, pose, buffers);
        pose.popPose();
    }

    private void renderDoor(CryopodBlockEntity pod, BlockState state, float partialTick, PoseStack pose,
                            MultiBufferSource buffers, int light) {
        float open = 0.0F;
        if (state.getValue(CryopodBlock.OPEN)) {
            open = 1.0F;
            if (pod.getLevel() != null && pod.openedAt() != Long.MIN_VALUE) {
                float t = (pod.getLevel().getGameTime() - pod.openedAt() + partialTick) / SWING_TICKS;
                open = Mth.clamp(t, 0.0F, 1.0F);
                open = 1.0F - (1.0F - open) * (1.0F - open); // eases out, like a heavy door
            }
        }
        BakedModel door = Minecraft.getInstance().getModelManager().getModel(DOOR);
        pose.pushPose();
        // The hinge runs up the door's west edge, at the front of the pod.
        pose.translate(2.0 / 16.0, 0.0, 1.0 / 16.0);
        pose.mulPose(Axis.YP.rotationDegrees(open * SWING_DEGREES));
        pose.translate(-2.0 / 16.0, 0.0, -1.0 / 16.0);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.translucentCullBlockSheet()), null, door, 1.0F, 1.0F, 1.0F, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
        pose.popPose();
    }

    /** The Iteration on the panel above the door, facing out, and a heart with the count fitted (#1176). */
    private void renderPanel(CryopodBlockEntity pod, PoseStack pose, MultiBufferSource buffers) {
        Component line = pod.iteration() > 0
                ? Component.translatable("exile_frontier.cryo.panel", pod.iteration())
                : Component.translatable("exile_frontier.cryo.panel.empty");
        if (pod.hearts() > 0) line = line.copy().append(Component.literal("  \u2764 " + pod.hearts()));
        pose.pushPose();
        // The panel is the front face of the top cap, 30-32 px up, at z = 0 (north).
        pose.translate(0.5, 31.0 / 16.0, -0.005);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        float scale = 1.0F / 100.0F;
        pose.scale(scale, -scale, scale);
        float x = -font.width(line) / 2.0F;
        font.drawInBatch(line, x, -font.lineHeight / 2.0F, PANEL_COLOUR, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, 0xF000F0);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CryopodBlockEntity pod) {
        return new AABB(pod.getBlockPos()).inflate(1.0, 2.0, 1.0);
    }
}
