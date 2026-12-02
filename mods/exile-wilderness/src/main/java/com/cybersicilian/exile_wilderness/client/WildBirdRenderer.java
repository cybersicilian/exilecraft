package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildBird;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.EnumMap;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The eight birds (#1777): four builds of two models, each kind at its own size with its own sheet. */
public final class WildBirdRenderer extends MobRenderer<WildBird, WildBirdModel> {
    static final Map<WildBird.Build, ModelLayerLocation> LAYERS = new EnumMap<>(WildBird.Build.class);

    static {
        for (WildBird.Build b : WildBird.Build.values()) {
            LAYERS.put(b, new ModelLayerLocation(ExileWilderness.id("bird/" + b.name().toLowerCase(java.util.Locale.ROOT)), "main"));
        }
    }

    private final ResourceLocation texture;

    public WildBirdRenderer(EntityRendererProvider.Context ctx, WildBird.Kind kind) {
        super(ctx, new WildBirdModel(ctx.bakeLayer(LAYERS.get(kind.build)), kind.build), 0.2F * kind.scale);
        texture = ExileWilderness.id("textures/entity/bird/" + kind.id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(WildBird bird) {
        return texture;
    }

    @Override
    protected float getBob(WildBird bird, float partialTick) {
        return bird.wing(partialTick);
    }

    @Override
    protected void scale(WildBird bird, PoseStack pose, float partialTick) {
        float s = bird.kind.scale * (bird.isBaby() ? 0.55F : 1.0F);
        pose.scale(s, s, s);
    }
}
