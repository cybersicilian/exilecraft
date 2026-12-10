package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.vitals.Vitals;
import tictim.paraglider.api.vessel.VesselContainer;

/**
 * Paraglider's Heart Containers and Stamina Vessels, bought from Goddess Statues with Spirit Orbs, are the pack's
 * health and stamina vessels (Ian, 2026-12-09: pools grow from items, never from levels). Each counts as one raise of
 * its pool in {@link Vitals}: a Heart Container +1 health on every limb, a Stamina Vessel +10 stamina. First Aid
 * ignores vanilla max health ({@code scaleMaxHealth = false}), so without this a Heart Container gave the body
 * nothing. Loaded only with Paraglider.
 */
public final class ParagliderVessels {
    private ParagliderVessels() {}

    public static void init() {
        Vitals.provideVessels((player, pool) -> {
            VesselContainer v = VesselContainer.get(player);
            return switch (pool) {
                case VITALITY -> v.heartContainer();
                case STAMINA -> v.staminaVessel();
                case FOCUS -> 0;
            };
        });
    }
}
