package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import java.util.Optional;

/**
 * Draws any {@link BossShot}: its own model ({@code geo/entity/<model>.geo.json}, its skin and glowmask) centred on
 * its box and turned so the model's front (-z, as every boss model faces) points along its flight, as an arrow is,
 * while its {@code flight} clip plays. Only the bone {@code look_<n>} for the shot's look shows. A boss's new
 * projectile registers one of these with its model's name and needs nothing else here.
 */
public class BossShotRenderer<T extends BossShot> extends BossGeoRenderer<T> {
    public BossShotRenderer(EntityRendererProvider.Context context, String model) {
        super(context, new Model<>(model), 0.0F);
    }

    /**
     * Centred on its box, yawed to its heading and pitched to its climb (a projectile's own rotation: yaw
     * {@code atan2(dx, dz)}, pitch up positive), the model first turned about so its front (-z) leads.
     */
    @Override
    protected void applyRotations(T shot, PoseStack pose, float age, float yaw, float partial, float scale) {
        pose.translate(0.0F, shot.getBbHeight() / 2.0F / scale, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partial, shot.yRotO, shot.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partial, shot.xRotO, shot.getXRot())));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
    }

    private static final class Model<T extends BossShot> extends DefaultedEntityGeoModel<T> {
        Model(String model) {
            super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, model));
        }

        @Override
        public void setCustomAnimations(T shot, long instanceId, AnimationState<T> state) {
            super.setCustomAnimations(shot, instanceId, state);
            for (int i = 0; ; i++) {
                Optional<GeoBone> look = getBone("look_" + i);
                if (look.isEmpty()) return;
                look.get().setHidden(i != shot.look());
            }
        }
    }
}
