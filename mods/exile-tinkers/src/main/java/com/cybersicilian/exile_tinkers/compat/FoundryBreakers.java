package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/**
 * Which Tinkers tools cut the Sunken Foundry's stone (Exile Frontier, #65). Ian's rule: the first Nether-side
 * Tinkers metal, so a tool whose head is in the material tag {@code #exile_tinkers:foundry_breakers} (cobalt and
 * the alloys made from it) qualifies; Scorchsteel from the Keeper does not. The tag is data, so the pack can move
 * the line without code.
 */
public final class FoundryBreakers {
    public static final TagKey<IMaterial> MATERIALS = MaterialManager.getTag(ExileTinkers.id("foundry_breakers"));
    private static final String FRONTIER = "exile_frontier";

    private FoundryBreakers() {
    }

    /** True when any head part of the tool is a breaker material. */
    public static boolean isBreaker(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        List<MaterialStatsId> statTypes = ToolMaterialHook.stats(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        for (int i = 0; i < statTypes.size() && i < materials.size(); i++) {
            if (HeadMaterialStats.ID.equals(statTypes.get(i)) && registry.isInTag(materials.get(i).getId(), MATERIALS)) {
                return true;
            }
        }
        return false;
    }

    /** Registers the test with Frontier when it is present. Frontier's classes are only touched in FrontierCompat. */
    public static void hookFrontier() {
        if (ModList.get().isLoaded(FRONTIER)) {
            FrontierCompat.registerBreaker();
            ExileTinkers.LOGGER.info("Foundry stone breaker registered: heads in #{}", MATERIALS.location());
        }
    }
}
