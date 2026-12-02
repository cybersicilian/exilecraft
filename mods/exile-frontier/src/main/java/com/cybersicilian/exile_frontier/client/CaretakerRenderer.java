package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.CaretakerModel;
import com.cybersicilian.exile_frontier.foundry.CaretakerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The Caretaker. Its one good lens and the last coals in its grate glow, and now and then gutter. */
public class CaretakerRenderer extends MobRenderer<CaretakerEntity, CaretakerModel> {
    private static final ResourceLocation TEXTURE = ExileFrontier.id("textures/entity/caretaker.png");
    private static final ResourceLocation GLOW = ExileFrontier.id("textures/entity/caretaker_glow.png");

    public CaretakerRenderer(EntityRendererProvider.Context context) {
        super(context, new CaretakerModel(context.bakeLayer(CaretakerModel.LAYER)), 0.5F);
        addLayer(new GlowLayer<>(this, GLOW, CaretakerRenderer::lamp));
    }

    private static float lamp(CaretakerEntity caretaker, float partialTick) {
        float time = caretaker.tickCount + partialTick;
        float steady = 0.7F + 0.08F * Mth.sin(time * 0.07F);
        boolean gutters = Mth.sin(time * 0.031F) + Mth.sin(time * 0.0173F) > 1.75F;
        return gutters ? steady * (0.35F + 0.3F * Mth.sin(time * 1.9F)) : steady;
    }

    @Override
    public ResourceLocation getTextureLocation(CaretakerEntity entity) {
        return TEXTURE;
    }
}
