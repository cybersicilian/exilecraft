package com.cybersicilian.exile_tinkers.act0.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What a piece of work on the ground is becoming, shown in the world rather than told (Ian, 2026-11-30: knapping
 * showed only an outline): the finished part, in the work's own material, small and turning slowly above the work like
 * a reference piece held up beside it. Shared by every work surface that makes a Tinkers part (knapping, carving, the
 * forge's anvil); the caller hands it the part and the height of the work's top.
 *
 * <p>The look-at panel reads the same target via {@link com.cybersicilian.exile_core.api.WorkPreview}.
 * A name drawn over the part would cover the cells when viewed from above.
 */
public final class TargetGhost {
    /** Height above the work's top, the part's size, and how fast it turns (degrees a tick). */
    private static final float LIFT = 0.42F;
    private static final float SIZE = 0.28F;
    private static final float TURN = 1.5F;

    private TargetGhost() {
    }

    public static void render(ItemStack part, float top, float partialTick, Level level, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        if (part.isEmpty()) {
            return;
        }
        float time = level.getGameTime() + partialTick;
        float bob = 0.025F * Mth.sin(time / 14.0F);
        pose.pushPose();
        pose.translate(0.5F, top + LIFT + bob, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees((time * TURN) % 360.0F));
        pose.scale(SIZE, SIZE, SIZE);
        Minecraft.getInstance().getItemRenderer().renderStatic(part, ItemDisplayContext.FIXED, light, overlay, pose,
                buffers, level, 0);
        pose.popPose();
    }
}
