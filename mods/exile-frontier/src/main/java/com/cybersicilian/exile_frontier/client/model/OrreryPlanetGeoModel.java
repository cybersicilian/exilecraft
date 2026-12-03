package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.OrreryPlanetEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A loose planet of the Gale Orrery ({@code geo/entity/orrery_planet.geo.json}): the green one or the blue one with its
 * moon. It cracks as it is hurt ({@code <planet>_crack1} under two thirds of its health, {@code _crack2} under a
 * third), so you can see it will break.
 */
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
        String shown = blue ? "planet_b" : "planet_a";
        float health = planet.getHealth() / planet.getMaxHealth();
        getBone(shown + "_crack1").ifPresent(b -> b.setHidden(health > 2.0F / 3.0F));
        getBone(shown + "_crack2").ifPresent(b -> b.setHidden(health > 1.0F / 3.0F));
    }
}
