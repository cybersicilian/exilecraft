package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.TerracottaGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The fired item and its life-size form use the same geometry. */
final class GuardRenderer extends EntityRenderer<TerracottaGuard> {
    private final ItemRenderer items;
    private final ItemStack figure = new ItemStack(PotteryRegistry.FIRED_GUARD.get());

    GuardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = .42f;
        items = ctx.getItemRenderer();
    }

    @Override public ResourceLocation getTextureLocation(TerracottaGuard guard) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override public void render(TerracottaGuard guard,float yaw,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light) {
        pose.pushPose();
        pose.translate(0,1,0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - guard.getYRot()));
        pose.scale(2,2,2);
        items.renderStatic(figure, ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,buffers,guard.level(),guard.getId());
        pose.popPose();
        super.render(guard,yaw,partial,pose,buffers,light);
    }
}
