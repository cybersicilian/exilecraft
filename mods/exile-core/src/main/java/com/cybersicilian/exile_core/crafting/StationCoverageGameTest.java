package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every crafting recipe has a station (#165; design: Crafting, "every shaped and shapeless recipe is assigned to a
 * station"): after the data loads, each recipe of {@link RecipeType#CRAFTING} the server knows resolves, through
 * {@link StationAssignments#assign}, to a station one of the {@code data/<ns>/exile/stations/*.json} files defines.
 * A recipe sent to a station no file defines (a typo in a station file's id, a {@link StationKind} without its file)
 * would craft nowhere. Also checks the stump's (the default) and your own grid's files loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StationCoverageGameTest {
    private StationCoverageGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void everyCraftingRecipeHasAStation(GameTestHelper h) {
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        Set<ResourceLocation> defined = StationAssignments.INSTANCE.stations().stream()
                .map(StationAssignments.Station::id).collect(Collectors.toSet());
        if (!defined.contains(StationAssignments.STUMP) || !defined.contains(StationAssignments.HAND)) {
            h.fail("the stump and hand station files must load; defined: " + defined);
            return;
        }
        List<String> orphans = new ArrayList<>();
        int checked = 0;
        for (RecipeHolder<CraftingRecipe> recipe : h.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            checked++;
            ResourceLocation at = StationAssignments.INSTANCE.assign(recipe, registries).station();
            if (!defined.contains(at)) orphans.add(recipe.id() + " -> " + at);
        }
        if (checked == 0) h.fail("no crafting recipes loaded");
        else if (!orphans.isEmpty()) h.fail(orphans.size() + " of " + checked + " crafting recipes go to an undefined station: "
                + String.join("; ", orphans.subList(0, Math.min(20, orphans.size()))));
        else h.succeed();
    }
}
