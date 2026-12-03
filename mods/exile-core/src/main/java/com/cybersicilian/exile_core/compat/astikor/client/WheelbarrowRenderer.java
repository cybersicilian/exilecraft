package com.cybersicilian.exile_core.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.WheelbarrowEntity;
import com.jusipat.astikorcartsredux.client.renderer.entity.DrawnRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the barrow in its own wood ({@link WheelbarrowClient} paints the texture) and the load in its tray: up to four
 * of what it holds most of, blocks as small blocks and anything else lying flat, tilting with the tray.
 */
public final class WheelbarrowRenderer extends DrawnRenderer<WheelbarrowEntity, WheelbarrowModel> {
    /** Where the four loads sit, in px from the axle (x, z), on the tray floor. */
    private static final float[][] SPOTS = {{-3F, 9F}, {3F, 9F}, {-3F, 15F}, {3F, 15F}};
    private static final float FLOOR = -2.0F;
    private static final float BLOCK = 0.36F;

    public WheelbarrowRenderer(EntityRendererProvider.Context context) {
        super(context, new WheelbarrowModel(context.bakeLayer(WheelbarrowModel.LAYER)));
        this.shadowRadius = 0.6F;
    }

    @Override
    protected void renderContents(WheelbarrowEntity barrow, float delta, PoseStack pose, MultiBufferSource buffers, int light) {
        NonNullList<ItemStack> cargo = barrow.getCargo();
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        model.body().translateAndRotate(pose);
        for (int i = 0; i < cargo.size() && i < SPOTS.length; i++) {
            ItemStack load = cargo.get(i);
            if (load.isEmpty()) continue;
            pose.pushPose();
            pose.translate(SPOTS[i][0] / 16.0F, FLOOR / 16.0F, SPOTS[i][1] / 16.0F);
            pose.scale(-1.0F, -1.0F, 1.0F); // back to y up for the block and item renderers
            if (load.getItem() instanceof BlockItem block) {
                pose.scale(BLOCK, BLOCK, BLOCK);
                pose.translate(-0.5, 0.0, -0.5);
                mc.getBlockRenderer().renderSingleBlock(block.getBlock().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            } else {
                pose.translate(0.0, 0.03, 0.0);
                pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                pose.scale(0.4F, 0.4F, 0.4F);
                mc.getItemRenderer().renderStatic(load, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                        barrow.level(), barrow.getId() + i);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(WheelbarrowEntity barrow) {
        return WheelbarrowClient.texture(barrow.getWoodType());
    }
}
