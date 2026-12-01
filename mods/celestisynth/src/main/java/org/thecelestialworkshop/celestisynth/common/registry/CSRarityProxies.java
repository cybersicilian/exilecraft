package org.thecelestialworkshop.celestisynth.common.registry;

import net.minecraft.Util;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Rarity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import org.thecelestialworkshop.celestisynth.util.ExtraUtil;

import java.util.function.UnaryOperator;

/**
 * The enum-extension parameters for the celestial rarity ({@code META-INF/enumextensions.json}). Vanilla's
 * {@code Rarity} loads this class while it initialises, so nothing here may read the enum value; that is
 * {@link CSRarityTypes#CELESTIAL}. The style cycles the celestial name colour, as upstream's RarityMixin did.
 */
public final class CSRarityProxies {
    public static final EnumProxy<Rarity> CELESTIAL = new EnumProxy<>(Rarity.class, -1, "celestisynth:celestial",
            (UnaryOperator<Style>) style -> ExtraUtil.getCelestialStyle(style, (int) (Util.getMillis() / 50L)));

    private CSRarityProxies() {
    }
}
