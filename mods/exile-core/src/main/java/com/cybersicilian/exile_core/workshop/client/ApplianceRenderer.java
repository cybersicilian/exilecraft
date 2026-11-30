package com.cybersicilian.exile_core.workshop.client;

import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A Core appliance's batch, seen in the world (docs/workshops-in-the-world.md, #1156, #1161): while it works, its first
 * ingredient lies in it, turning slowly; when it is done, the products sit on top, bobbing, until they are taken.
 */
public final class ApplianceRenderer implements BlockEntityRenderer<ApplianceBlockEntity> {
    public ApplianceRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(ApplianceBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        long time = be.getLevel().getGameTime();
        List<ItemStack> done = be.shownDone();
        if (!done.isEmpty()) {
            for (int i = 0; i < Math.min(3, done.size()); i++) {
                double bob = Math.sin((time + partialTick) / 8.0 + i) * 0.03;
                draw(pose, buffers, light, done.get(i), 0.5 + (i - (Math.min(3, done.size()) - 1) / 2.0) * 0.22,
                        0.95 + bob, 0.5, (time + partialTick) * 2 % 360, 0.35f);
            }
            return;
        }
        if (be.working() && !be.shownWorking().isEmpty()) {
            draw(pose, buffers, light, be.shownWorking(), 0.5, 0.55, 0.5, (time + partialTick) % 360, 0.3f);
        }
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack,
                             double x, double y, double z, float spin, float scale) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
        pose.popPose();
    }
}
