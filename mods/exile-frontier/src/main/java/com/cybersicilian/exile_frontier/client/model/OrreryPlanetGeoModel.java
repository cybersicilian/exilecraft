package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.OrreryPlanetEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** A loose planet of the Gale Orrery ({@code geo/entity/orrery_planet.geo.json}): the green one or the blue one with its moon. */
public class OrreryPlanetGeoModel extends DefaultedEntityGeoModel<OrreryPlanetEntity> {
    public OrreryPlanetGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "orrery_planet"));
    }

    @Override
    public void setCustomAnimations(OrreryPlanetEntity planet, long instanceId, AnimationState<OrreryPlanetEntity> state) {
        super.setCustomAnimations(planet, instanceId, state);
        boolean blue = planet.look() == 1;
        getBone("planet_a").ifPresent(b -> b.setHidden(blue));
        getBone("planet_b").ifPresent(b -> b.setHidden(!blue));
    }
}
