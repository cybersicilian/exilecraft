package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.larder.LarderBlockEntity;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The cuts on a larder's hooks (docs/food-systems.md § The slice): each hangs under its bone hook, facing out of the
 * frame. A cured cut hangs still; one still curing turns a little in the draught, so the frame shows at a glance which
 * are done. The hook positions match the block model's ({@code models/block/larder.json}).
 */
public final class LarderRenderer implements BlockEntityRenderer<LarderBlockEntity> {
    private static final float[] HOOK_X = {0.2f, 0.4f, 0.6f, 0.8f};
    private static final float HANG_Y = 0.45f, SCALE = 0.35f;
    private final ItemRenderer items;

    private LarderRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ExileFood.LARDER_BE.get(), LarderRenderer::new);
    }

    @Override
    public void render(LarderBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        float t = level.getGameTime() + partialTick;
        int seed = (int) be.getBlockPos().asLong();
        float yaw = 180f - be.getBlockState().getValue(FacingEntityBlock.FACING).toYRot();
        for (int i = 0; i < Curing.HOOKS; i++) {
            ItemStack cut = be.cut(i);
            if (cut.isEmpty()) continue;
            pose.pushPose();
            pose.translate(0.5f, 0f, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(HOOK_X[i] - 0.5f, HANG_Y, 0f);
            if (!be.cured(i)) pose.mulPose(Axis.YP.rotationDegrees(12f * (float) Math.sin(t / 30f + i * 1.7f)));
            pose.scale(SCALE, SCALE, SCALE);
            items.renderStatic(cut, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, seed + i);
            pose.popPose();
        }
    }
}
