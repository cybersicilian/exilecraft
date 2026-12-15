package com.cybersicilian.exile_core.loot.find.client;

import com.cybersicilian.exile_core.loot.find.FindBlockEntity;
import com.cybersicilian.exile_core.loot.find.Spread;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a spread find (#3324): what this player has yet to take of their own roll, laid flat on the table top where {@link Spread}
 * puts it. The other finds have models of their own and draw nothing here. The server sends each player only their
 * own list ({@link FindBlockEntity#shown}), so two players at one table each see what is still theirs.
 */
public final class SpreadRenderer implements BlockEntityRenderer<FindBlockEntity> {
    private final ItemRenderer items;

    public SpreadRenderer(BlockEntityRendererProvider.Context ctx) {
        this.items = ctx.getItemRenderer();
    }

    @Override
    public void render(FindBlockEntity find, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<ItemStack> shown = find.shown();
        if (shown.isEmpty() || !find.spread()) return;
        int[] top = Spread.tops(shown.size(), i -> !shown.get(i).isEmpty());
        for (int s = 0; s < Spread.SPOTS; s++) {
            if (top[s] < 0) continue;
            ItemStack stack = shown.get(top[s]);
            Spread.Spot at = Spread.spot(find.getBlockPos(), s);
            boolean block = items.getModel(stack, find.getLevel(), null, 0).isGui3d();
            pose.pushPose();
            pose.translate(at.x(), block ? 0.075f : 0.02f + s * 0.002f, at.z());   // each a hair above the last: no flicker where two overlap
            pose.mulPose(Axis.YP.rotationDegrees(at.yaw()));
            if (block) {
                pose.scale(0.3f, 0.3f, 0.3f);   // a block stands on the table
            } else {
                pose.mulPose(Axis.XP.rotationDegrees(90));   // a flat thing lies on it
                pose.scale(0.4f, 0.4f, 0.4f);
            }
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, find.getLevel(),
                    (int) find.getBlockPos().asLong() + s);
            pose.popPose();
        }
    }
}
