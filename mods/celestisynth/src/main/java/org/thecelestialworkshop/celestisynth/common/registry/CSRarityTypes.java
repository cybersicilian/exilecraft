package org.thecelestialworkshop.celestisynth.common.registry;

import net.minecraft.world.item.Rarity;

/** The celestial rarity, added to vanilla's Rarity enum through {@link CSRarityProxies}. */
public final class CSRarityTypes {
    public static final Rarity CELESTIAL = CSRarityProxies.CELESTIAL.getValue();

    private CSRarityTypes() {
    }
}
