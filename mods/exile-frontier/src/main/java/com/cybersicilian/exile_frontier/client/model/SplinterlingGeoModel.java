package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterlingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A splinterling's GeckoLib model ({@code geo/entity/splinterling.geo.json}, from the Matriarch's rig). A leg taken
 * off or its crystal popped hides by {@link BossWear}. The {@code shard} bone is the phase-two fragment's crystal
 * (#2047), not drawn on a splinterling.
 */
public class SplinterlingGeoModel extends DefaultedEntityGeoModel<SplinterlingEntity> {
    public SplinterlingGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinterling"));
    }

    @Override
    public void setCustomAnimations(SplinterlingEntity it, long instanceId, AnimationState<SplinterlingEntity> state) {
        super.setCustomAnimations(it, instanceId, state);
        getBone("shard").ifPresent(b -> b.setHidden(true));
        BossWear.apply(this, it.parts());
    }
}
