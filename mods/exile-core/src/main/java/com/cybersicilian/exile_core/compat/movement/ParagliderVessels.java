package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.vitals.PodFitting;
import com.cybersicilian.exile_core.vitals.Vitals;
import tictim.paraglider.api.vessel.VesselContainer;

/**
 * Paraglider's Heart Containers and Stamina Vessels, bought from Goddess Statues with Spirit Orbs, are the pack's
 * health and stamina vessels (Ian, 2026-12-09: pools grow from items, never from levels). Each counts as one raise of
 * its pool in {@link Vitals}: a Heart Container +1 health on every limb, a Stamina Vessel +10 stamina. First Aid
 * ignores vanilla max health ({@code scaleMaxHealth = false}), so without this a Heart Container gave the body
 * nothing. A Heart Container is fitted at a cryopod, not eaten from the hand ({@link PodFitting}, #1176): the
 * fitting is Paraglider's own give, up to its cap of 10. Loaded only with Paraglider.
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
        PodFitting.init(new PodFitting.Fitter() {
            @Override
            public boolean fit(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
                VesselContainer v = VesselContainer.get(player);
                if (v.giveHeartContainers(1, true, false) != 1) return false;   // at the cap
                return v.giveHeartContainers(1, false, true) == 1;
            }

            @Override
            public int fitted(net.minecraft.world.entity.player.Player player) {
                return VesselContainer.get(player).heartContainer();
            }
        });
    }
}
