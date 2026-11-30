package io.github.stainlessstasis.manifold.client.multiblock.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.stainlessstasis.manifold.client.multiblock.MultiblockPreviewRegistry;
import io.github.stainlessstasis.manifold.client.multiblock.MultiblockRenderer;
import io.github.stainlessstasis.manifold.multiblock.Multiblock;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a multiblock's model into a GUI panel.
 * <p>
 * 1.21.1 port (FORK.md): 26.1 renders this off-screen as a picture-in-picture texture; 1.21.1 has no such pass, so
 * the model is drawn straight into the GUI's buffers under inventory lighting, clipped to the panel.
 * TODO(#1141): check framing and lighting by eye in a dev client (Satiscraftory's building select screen).
 */
public final class MultiblockGuiRenderer {
    private MultiblockGuiRenderer() {}

    public static void render(
            GuiGraphics graphics, MultiblockRenderer<?, ?> renderer, Direction facing, long gameTime, int tintColor,
            int x0, int y0, int x1, int y1, float scale
    ) {
        graphics.enableScissor(x0, y0, x1, y1);
        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        // 26.1's getTranslateY put the model's base two thirds of the way down the panel.
        poseStack.translate((x0 + x1) / 2f, y0 + (y1 - y0) / 1.5f, 150);
        poseStack.scale(scale, scale, scale);
        Lighting.setupForEntityInInventory();
        renderer.submitGuiPreviewToBuffer(
                poseStack, graphics.bufferSource(), facing, LightTexture.FULL_BRIGHT, tintColor, gameTime % 360L
        );
        graphics.flush();
        Lighting.setupFor3DItems();
        poseStack.popPose();
        graphics.disableScissor();
    }

    public static @Nullable MultiblockRenderer<?, ?> rendererFor(Multiblock<?> multiblock) {
        BaseEntityBlock block = multiblock.getPreviewBlock();
        BlockEntity blockEntity = block.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
        if (blockEntity == null) return null;
        return MultiblockPreviewRegistry.get(blockEntity.getType());
    }
}
