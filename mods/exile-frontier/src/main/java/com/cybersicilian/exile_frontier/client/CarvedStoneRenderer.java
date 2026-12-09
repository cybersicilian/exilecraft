package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.carving.CarvedStoneBlock;
import com.cybersicilian.exile_frontier.carving.CarvedStoneBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Words cut in a carved stone's face: dark, flush with the stone, centred, shrunk to fit the face's width, lit by
 * the air in front of it. Like cut letters, they fade out past {@link #READ_DISTANCE} blocks.
 */
public class CarvedStoneRenderer implements BlockEntityRenderer<CarvedStoneBlockEntity> {
    private static final int CUT = 0xFF1A1611;
    private static final double READ_DISTANCE = 12;
    /** The writing area across the face, in blocks, leaving a margin of the stone round it. */
    private static final float AREA = 13f / 16f;
    private static final float MAX_SCALE = AREA / 84f;

    private final Font font;

    public CarvedStoneRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(CarvedStoneBlockEntity stone, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        List<Component> lines = stone.lines();
        Minecraft mc = Minecraft.getInstance();
        if (lines.isEmpty() || mc.level == null || mc.gameRenderer.getMainCamera().getPosition()
                .distanceToSqr(Vec3.atCenterOf(stone.getBlockPos())) > READ_DISTANCE * READ_DISTANCE) {
            return;
        }
        Direction facing = stone.getBlockState().getValue(CarvedStoneBlock.FACING);
        int lit = LevelRenderer.getLightColor(mc.level, stone.getBlockPos().relative(facing)); // the block itself is dark
        int widest = 1;
        for (Component line : lines) {
            widest = Math.max(widest, font.width(line));
        }
        int step = font.lineHeight + 1;
        float scale = Math.min(MAX_SCALE, Math.min(AREA / widest, AREA / (lines.size() * step)));
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot())); // local +z looks out of the face
        pose.translate(0, lines.size() * step * scale / 2f, 0.502);
        pose.scale(scale, -scale, scale);
        int y = 0;
        for (Component line : lines) {
            font.drawInBatch(line, -font.width(line) / 2f, y, CUT, false, pose.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, lit);
            y += step;
        }
        pose.popPose();
    }
}
