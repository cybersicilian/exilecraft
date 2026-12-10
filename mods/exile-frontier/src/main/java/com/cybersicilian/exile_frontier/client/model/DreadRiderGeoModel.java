package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadRiderEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A Dread Queen's rider ({@code geo/entity/dread_rider.geo.json}, its animations, skin and glowmask): knight, horse and
 * standard in one model. A torn standard and a broken foreleg show through
 * {@link BossWear} until it remounts whole.
 */
public class DreadRiderGeoModel extends DefaultedEntityGeoModel<DreadRiderEntity> {
    public DreadRiderGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "dread_rider"), false);
    }

    @Override
    public void setCustomAnimations(DreadRiderEntity rider, long instanceId, AnimationState<DreadRiderEntity> state) {
        super.setCustomAnimations(rider, instanceId, state);
        if (rider instanceof Parted parted) BossWear.apply(this, parted.parts());
    }
}
