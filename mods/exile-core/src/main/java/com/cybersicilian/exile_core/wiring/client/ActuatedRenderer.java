package com.cybersicilian.exile_core.wiring.client;

import com.cybersicilian.exile_core.wiring.ActuatedBlockEntity;
import com.cybersicilian.exile_core.wiring.WireReveal;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Draws an actuated block that has stepped aside (#3388) only for a player who reveals wires (a wrench in hand or the
 * wiring lens): its held block, shrunk a little so it reads as a ghost. Everyone else sees through it.
 */
public final class ActuatedRenderer implements BlockEntityRenderer<ActuatedBlockEntity> {
    private static final float SCALE = 0.7f;

    public ActuatedRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(ActuatedBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!WireReveal.shown()) return;
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(-0.5f, -0.5f, -0.5f);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(be.held(), pose, buffers, light, overlay);
        pose.popPose();
    }
}
