package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.GearRackBlock;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a gear rack holds, drawn where it hangs (#389): a weapon rack's four pieces upright side by side, blade or head
 * up, against its board; an armour rack's set down its post, head to feet, facing out. Other storage boxes draw
 * nothing here.
 */
public final class GearRackRenderer implements BlockEntityRenderer<StorageBoxBlockEntity> {
    public GearRackRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(StorageBoxBlockEntity box, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = box.getBlockState();
        if (!(state.getBlock() instanceof GearRackBlock rack)) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(GearRackBlock.FACING).toYRot()));
        for (int i = 0; i < GearRackBlock.PLACES; i++) {
            ItemStack stack = box.getItem(i);
            if (stack.isEmpty()) continue;
            pose.pushPose();
            if (rack.kind() == GearRackBlock.Kind.WEAPONS) {
                // across the board, left to right as you face it; a sword's icon runs corner to corner, so turn it upright
                pose.translate(-0.375 + i * 0.25, 0.55, 0.06);
                pose.mulPose(Axis.ZP.rotationDegrees(45));
                pose.scale(0.7f, 0.7f, 0.7f);
            } else {
                pose.translate(0, 0.86 - i * 0.24, 0.12);
                pose.scale(0.42f, 0.42f, 0.42f);
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, box.getLevel(), (int) box.getBlockPos().asLong() + i);
            pose.popPose();
        }
        pose.popPose();
    }
}
