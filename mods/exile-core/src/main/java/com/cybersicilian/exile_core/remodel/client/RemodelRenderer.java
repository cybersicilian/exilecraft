package com.cybersicilian.exile_core.remodel.client;

import java.util.HashMap;
import java.util.Map;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.remodel.ClipStates;
import com.cybersicilian.exile_core.remodel.Remodel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Draws a {@link Remodel}'s mob with our model: its variant's skin, its head turned toward what it looks at over the
 * clip (except asleep), half size as a baby, the bones its state, variant and dye call for (see {@link Remodel}), a
 * dyed hat in its dye's colour, and its glowmask lit while its glow flag holds.
 */
public class RemodelRenderer<E extends Entity> extends GeoReplacedEntityRenderer<E, RemodelAnimatable> {
    private static final String DYE = "dye";
    private static final String ONLY = "only_";

    public RemodelRenderer(EntityRendererProvider.Context context, RemodelAnimatable animatable) {
        super(context, new Model(animatable.remodel()), animatable);
        animatable.attach(getGeoModel());
        this.shadowRadius = animatable.remodel().shadow();
        String glow = animatable.remodel().glow();
        if (glow != null) {
            addRenderLayer(new AutoGlowingGeoLayer<>(this) {
                @Override
                public void render(PoseStack pose, RemodelAnimatable animatable, BakedGeoModel baked,
                        @Nullable RenderType type, MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                        float partial, int light, int overlay) {
                    Entity entity = getCurrentEntity();
                    if (entity != null && ClipStates.flag(entity, glow)) {
                        super.render(pose, animatable, baked, type, buffers, buffer, partial, light, overlay);
                    }
                }
            });
        }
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

    @Override
    public void renderRecursively(PoseStack pose, RemodelAnimatable animatable, GeoBone bone, RenderType type,
            MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender, float partialTick, int light,
            int overlay, int colour) {
        DyeColor dye = bone.getName().startsWith(DYE) && getCurrentEntity() != null ? ClipStates.dye(getCurrentEntity()) : null;
        int tint = dye == null ? colour : FastColor.ARGB32.multiply(colour, 0xFF000000 | dye.getTextureDiffuseColor());
        super.renderRecursively(pose, animatable, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, tint);
    }

    /** The remodel's files, the skin of the mob being drawn, and which of its bones show. */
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
            return skin(variant(entity));
        }

        @Override
        public void setCustomAnimations(RemodelAnimatable animatable, long instanceId, AnimationState<RemodelAnimatable> state) {
            Entity entity = state.getData(DataTickets.ENTITY);
            if (entity == null) return;
            String variant = variant(entity);
            boolean dyed = ClipStates.dye(entity) != null;
            for (GeoBone bone : getAnimationProcessor().getRegisteredBones()) {
                String name = bone.getName();
                String flag = remodel.shows().get(name);
                if (flag != null) bone.setHidden(!ClipStates.flag(entity, flag));
                else if (name.startsWith(ONLY)) bone.setHidden(!name.startsWith(ONLY + variant));
                else if (name.startsWith(DYE)) bone.setHidden(!dyed);
            }
            EntityModelData look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (look == null || "sleep".equals(ClipStates.pick(entity, remodel, animatable::ticks))) return;
            getBone("head").ifPresent(head -> {
                head.setRotX(head.getRotX() + look.headPitch() * Mth.DEG_TO_RAD);
                head.setRotY(head.getRotY() + look.netHeadYaw() * Mth.DEG_TO_RAD);
            });
        }

        private String variant(@Nullable Entity entity) {
            String variant = entity == null ? null : ClipStates.variant(entity);
            return variant == null ? remodel.fallback() : variant;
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
