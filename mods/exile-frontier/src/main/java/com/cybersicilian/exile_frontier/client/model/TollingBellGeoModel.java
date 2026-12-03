package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingBellEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A loose bell's GeckoLib model ({@code geo/entity/tolling_bell.geo.json}, built with the Tolling Ring's): its mouth
 * lights as it lunges.
 */
public class TollingBellGeoModel extends DefaultedEntityGeoModel<TollingBellEntity> {
    public TollingBellGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_bell"));
    }

    @Override
    public void setCustomAnimations(TollingBellEntity bell, long instanceId, AnimationState<TollingBellEntity> state) {
        super.setCustomAnimations(bell, instanceId, state);
        boolean lit = bell.lunging();
        getBone("bell_glow").ifPresent(b -> b.setHidden(!lit));
    }
}
