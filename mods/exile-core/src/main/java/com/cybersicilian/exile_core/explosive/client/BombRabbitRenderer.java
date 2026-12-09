package com.cybersicilian.exile_core.explosive.client;

import com.cybersicilian.exile_core.explosive.ChargeKind;
import com.cybersicilian.exile_core.explosive.Explosives;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.RabbitModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RabbitRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** A rabbit, its own coat, with a powder bomb riding on its back. */
public final class BombRabbitRenderer extends RabbitRenderer {
    public BombRabbitRenderer(EntityRendererProvider.Context context) {
        super(context);
        addLayer(new Pack(this, context.getItemRenderer()));
    }

    /** The bomb, upright on the rabbit's back and turned to show from the side. */
    private static final class Pack extends RenderLayer<Rabbit, RabbitModel<Rabbit>> {
        /** Where the back is in the model's space (y down from the feet's 1.5) and how big the bomb is, in blocks. */
        private static final float BACK_Y = 1.06F, BACK_Z = 0.1F, SIZE = 0.35F;
        private final ItemRenderer items;
        private ItemStack bomb = ItemStack.EMPTY;

        Pack(RenderLayerParent<Rabbit, RabbitModel<Rabbit>> parent, ItemRenderer items) {
            super(parent);
            this.items = items;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Rabbit rabbit, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (bomb.isEmpty()) bomb = new ItemStack(Explosives.CHARGES.get(ChargeKind.POWDER_BOMB).get());
            pose.pushPose();
            pose.translate(0.0F, BACK_Y, BACK_Z);
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.mulPose(Axis.YP.rotationDegrees(90.0F));
            pose.scale(SIZE, SIZE, SIZE);
            items.renderStatic(bomb, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, rabbit.level(), rabbit.getId());
            pose.popPose();
        }
    }
}
