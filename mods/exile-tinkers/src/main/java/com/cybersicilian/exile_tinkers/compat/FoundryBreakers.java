package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;

/**
 * Which Tinkers tools cut the Sunken Foundry's stone (Exile Frontier, #65). Ian's rule: the first Nether-side
 * Tinkers metal, so a tool whose head is in the material tag {@code #exile_tinkers:foundry_breakers} (Cinderite, the
 * Slag Regent's metal, whose Slagcutter cuts it fastest; cobalt and the alloys made from it) qualifies; Scorchsteel
 * from the Keeper does not. The tag is data, so the pack can move the line without code.
 */
public final class FoundryBreakers {
    public static final TagKey<IMaterial> MATERIALS = MaterialManager.getTag(ExileTinkers.id("foundry_breakers"));
    private static final String FRONTIER = "exile_frontier";

    private FoundryBreakers() {
    }

    /** True when any head part of the tool is a breaker material. */
    public static boolean isBreaker(ItemStack stack) {
        return HeadMaterials.anyHeadIn(stack, MATERIALS);
    }

    /** Registers the test with Frontier when it is present. Frontier's classes are only touched in FrontierCompat. */
    public static void hookFrontier() {
        if (ModList.get().isLoaded(FRONTIER)) {
            FrontierCompat.registerBreaker();
            FrontierCompat.registerUnbinder();
            FrontierCompat.registerLocks();   // Passkey opens the Cast Lock and the hangar lock (#3002)
            FrontierCompat.registerTintedLens();   // a lens set in a helmet answers the Choir's Flare (#3454)
            FrontierCompat.registerHollowFittings();
            FrontierCompat.registerDisjoint();   // Drawsteel strikes a breakable part harder (#3078)
            ExileTinkers.LOGGER.info("Foundry stone breaker registered: heads in #{}", MATERIALS.location());
        }
    }
}
