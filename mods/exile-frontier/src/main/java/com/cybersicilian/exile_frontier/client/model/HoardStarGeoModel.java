package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HoardStarEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A loose star of the Hollow Star's hoard ({@code geo/entity/hoard_star.geo.json}, clips {@code star_spin},
 * {@code star_free}). The Last Star is the same star at twice the size.
 */
public class HoardStarGeoModel extends DefaultedEntityGeoModel<HoardStarEntity> {
    public HoardStarGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "hoard_star"));
    }

    @Override
    public void setCustomAnimations(HoardStarEntity star, long instanceId, AnimationState<HoardStarEntity> state) {
        super.setCustomAnimations(star, instanceId, state);
        if (!star.last()) return;
        getAnimationProcessor().getRegisteredBones().stream().filter(b -> b.getParent() == null).forEach(b -> {
            b.setScaleX(b.getScaleX() * 2.0F);
            b.setScaleY(b.getScaleY() * 2.0F);
            b.setScaleZ(b.getScaleZ() * 2.0F);
        });
    }
}
