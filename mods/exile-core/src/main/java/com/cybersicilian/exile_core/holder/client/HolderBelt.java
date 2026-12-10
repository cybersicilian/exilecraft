package com.cybersicilian.exile_core.holder.client;

import com.cybersicilian.exile_core.holder.BeltSync;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Holders at the waist (docs/holders.md, {@link BeltSync}): up to three hang from the belt line, right hip, left hip,
 * then the small of the back, each at a third of an item's size and tilted as if tied on. They hang from the body part
 * after the species body has shaped it ({@code SpeciesBody.apply}), so a stocky or a tall build carries them at its own
 * waist.
 */
public final class HolderBelt extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** Where each one hangs on the body part, in sixteenths: x, y (down from the neck), z (forward is negative). */
    private static final float[][] SPOTS = {{-4.6F, 10.5F, -0.5F}, {4.6F, 10.5F, -0.5F}, {0F, 10.5F, 2.6F}};
    private static final float[] TURN = {90F, -90F, 0F};
    private static final float SCALE = 0.33F;

    HolderBelt(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model model : e.getSkins()) {
            if (e.getSkin(model) instanceof PlayerRenderer r) r.addLayer(new HolderBelt(r));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        List<ItemStack> belt = BeltSync.heard(p.getId());
        if (belt.isEmpty()) return;
        var items = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < Math.min(belt.size(), SPOTS.length); i++) {
            float[] at = SPOTS[i];
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            pose.translate(at[0] / 16F, at[1] / 16F, at[2] / 16F);
            pose.mulPose(Axis.YP.rotationDegrees(TURN[i]));
            pose.mulPose(Axis.ZP.rotationDegrees(180F));   // the item hangs upright, its top at the belt
            pose.mulPose(Axis.ZP.rotationDegrees((i % 2 == 0 ? 1 : -1) * (8F + limbSwingAmount * 10F * (float) Math.sin(limbSwing))));
            pose.scale(SCALE, SCALE, SCALE);
            CritterJarRenderer.onBelt = true;   // a jar on the belt shows its selected critter, not a terrarium
            try {
                items.renderStatic(belt.get(i), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffer, p.level(), p.getId() + i);
            } finally {
                CritterJarRenderer.onBelt = false;
            }
            pose.popPose();
        }
    }
}
