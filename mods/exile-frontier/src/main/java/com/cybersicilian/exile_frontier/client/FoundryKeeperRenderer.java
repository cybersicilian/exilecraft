package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.client.model.FoundryKeeperModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Foundry Keeper in cast iron, scaled to its 3.2-block hitbox. Its crucible chest and eye slits glow from
 * {@code foundry_keeper_glow.png}, pulsing with heat and cooling as it dies; it slumps rather than toppling over.
 */
public class FoundryKeeperRenderer extends MobRenderer<FoundryKeeperEntity, FoundryKeeperModel> {
    private static final ResourceLocation TEXTURE = ExileFrontier.id("textures/entity/foundry_keeper.png");
    private static final ResourceLocation GLOW = ExileFrontier.id("textures/entity/foundry_keeper_glow.png");
    private static final float SCALE = 1.25F;

    public FoundryKeeperRenderer(EntityRendererProvider.Context context) {
        super(context, new FoundryKeeperModel(context.bakeLayer(FoundryKeeperModel.LAYER)), 1.3F);
        addLayer(new GlowLayer<>(this, GLOW, FoundryKeeperRenderer::heat));
    }

    private static float heat(FoundryKeeperEntity keeper, float partialTick) {
        float time = keeper.tickCount + partialTick;
        float pulse = 0.88F + 0.1F * Mth.sin(time * 0.1F);
        float cooling = keeper.deathTime > 0 ? 1.0F - (keeper.deathTime + partialTick) / 20.0F : 1.0F;
        return pulse * cooling;
    }

    @Override
    protected void scale(FoundryKeeperEntity entity, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected float getFlipDegrees(FoundryKeeperEntity entity) {
        return 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(FoundryKeeperEntity entity) {
        return TEXTURE;
    }
}
