package com.cybersicilian.exile_core.remodel.client;

import java.util.HashMap;
import java.util.Map;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.remodel.ClipStates;
import com.cybersicilian.exile_core.remodel.Remodel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

/**
 * Draws a {@link Remodel}'s mob with our model: its variant's skin, its head turned toward what it looks at over the
 * clip (except asleep), and half size as a baby.
 */
public class RemodelRenderer<E extends Entity> extends GeoReplacedEntityRenderer<E, RemodelAnimatable> {
    public RemodelRenderer(EntityRendererProvider.Context context, RemodelAnimatable animatable) {
        super(context, new Model(animatable.remodel()), animatable);
        this.shadowRadius = animatable.remodel().shadow();
    }

    @Override
    public void render(E entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean baby = entity instanceof LivingEntity living && living.isBaby();
        if (baby) {
            pose.pushPose();
            pose.scale(0.5F, 0.5F, 0.5F);
        }
        super.render(entity, yaw, partialTick, pose, buffers, light);
        if (baby) pose.popPose();
    }

    /** The remodel's files, and the skin of the mob being drawn. */
    static final class Model extends GeoModel<RemodelAnimatable> {
        private final Remodel remodel;
        private final ResourceLocation geo;
        private final ResourceLocation animations;
        private final Map<String, ResourceLocation> skins = new HashMap<>();

        Model(Remodel remodel) {
            this.remodel = remodel;
            this.geo = at("geo/entity/remodel/" + remodel.model() + ".geo.json");
            this.animations = at("animations/entity/remodel/" + remodel.model() + ".animation.json");
        }

        @Override
        public ResourceLocation getModelResource(RemodelAnimatable animatable) {
            return geo;
        }

        @Override
        public ResourceLocation getAnimationResource(RemodelAnimatable animatable) {
            return animations;
        }

        @Override
        public ResourceLocation getTextureResource(RemodelAnimatable animatable) {
            return skin(remodel.fallback());
        }

        @Override
        public ResourceLocation getTextureResource(RemodelAnimatable animatable, GeoRenderer<RemodelAnimatable> renderer) {
            Entity entity = renderer instanceof GeoReplacedEntityRenderer<?, ?> r ? r.getCurrentEntity() : null;
            String variant = entity == null ? null : ClipStates.variant(entity);
            return skin(variant == null ? remodel.fallback() : variant);
        }

        @Override
        public void setCustomAnimations(RemodelAnimatable animatable, long instanceId, AnimationState<RemodelAnimatable> state) {
            Entity entity = state.getData(DataTickets.ENTITY);
            EntityModelData look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (entity == null || look == null || "sleep".equals(ClipStates.pick(entity, remodel.clips()))) return;
            getBone("head").ifPresent(head -> {
                head.setRotX(head.getRotX() + look.headPitch() * Mth.DEG_TO_RAD);
                head.setRotY(head.getRotY() + look.netHeadYaw() * Mth.DEG_TO_RAD);
            });
        }

        /** The variant's skin, or the fallback's when we drew none for it (a variant another pack adds). */
        private ResourceLocation skin(String variant) {
            ResourceLocation known = skins.get(variant);
            if (known != null) return known;
            ResourceLocation own = file(variant);
            boolean drawn = Minecraft.getInstance().getResourceManager().getResource(own).isPresent();
            ResourceLocation chosen = drawn ? own : file(remodel.fallback());
            skins.put(variant, chosen);
            return chosen;
        }

        private ResourceLocation file(String variant) {
            return at("textures/entity/remodel/" + remodel.model() + "_" + variant + ".png");
        }

        private static ResourceLocation at(String path) {
            return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
        }
    }
}
