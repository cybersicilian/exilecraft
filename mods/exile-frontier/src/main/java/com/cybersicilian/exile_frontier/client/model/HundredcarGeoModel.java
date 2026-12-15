package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Hundredcar's head ({@code geo/entity/hundredcar.geo.json}, its clips, skin, cracks and
 * {@code hundredcar_glowmask.png}, #3078). A crown petal struck off is gone from the crown ({@link BossWear}); the
 * cars behind it are not this model's: {@code client/HundredcarRenderer} draws the one car model down the train.
 */
public class HundredcarGeoModel extends DefaultedEntityGeoModel<HundredcarEntity> {
    public HundredcarGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "hundredcar"), false);
    }

    @Override
    public void setCustomAnimations(HundredcarEntity head, long instanceId, AnimationState<HundredcarEntity> state) {
        super.setCustomAnimations(head, instanceId, state);
        BossWear.apply(this, head.parts());
    }
}
