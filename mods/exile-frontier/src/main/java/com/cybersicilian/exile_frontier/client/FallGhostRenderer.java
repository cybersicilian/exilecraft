package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.echoes.FallGhostEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Remembered Fall's ghost (docs/bosses/21-echoes.md § Model: the same model and texture at 35% alpha in blue-white,
 * no glow, so it never reads as solid; #3111): the star's own figure drawn through every bone in one tint.
 */
public class FallGhostRenderer extends BossGeoRenderer<FallGhostEntity> {
    /** ARGB: 35% alpha, blue-white; the Second Memory's leader, fainter and violet; its follower, half-solid. */
    static final int TINT = 0x59C8DCFF, LEAD = 0x38B79CFF, HALF = 0x99C8DCFF;

    public FallGhostRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(ExileFrontier.id("remembered_fall")), 0.0F);
    }

    @Override
    public void renderCubesOfBone(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
        FallGhostEntity ghost = getAnimatable();
        int look = ghost == null ? 0 : ghost.look();
        int tint = look == 1 ? LEAD : look == 2 ? HALF : TINT;
        if (ghost != null && com.cybersicilian.exile_core.skills.SpiritLens.exposing(ghost)) {
            tint |= 0xff000000;
            light = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
        }
        super.renderCubesOfBone(pose, bone, buffer, light, overlay, tint);
    }
}
