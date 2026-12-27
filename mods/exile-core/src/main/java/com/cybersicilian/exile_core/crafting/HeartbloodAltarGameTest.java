package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HeartbloodAltarGameTest {
    private HeartbloodAltarGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void bindTheFirstCall(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.HEARTBLOOD_ALTAR).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity altar))
            throw new GameTestAssertException("missing altar");
        StationTiers.forget(h.getLevel(), altar.getBlockPos());
        altar.refreshTier();
        h.assertTrue(altar.places() == 6 && !altar.owns(2, 0), "the basin stays clear of the six wells");
        var recipes = h.getLevel().getRecipeManager();
        var registries = h.getLevel().registryAccess();
        var stations = StationAssignments.INSTANCE;
        var build = recipes.byKey(ResourceLocation.parse("exile_core:station/heartblood_altar")).orElseThrow();
        h.assertTrue(stations.allows(StationAssignments.STUMP, build, registries)
                && !stations.allows(altar.station(), build, registries), "build the altar before using it");
        if (!ModList.get().isLoaded("exile_frontier")) {
            h.succeed();
            return;
        }

        String suffix = ModList.get().isLoaded("create") ? "" : "_without_create";
        var fork = ResourceLocation.parse("exile_frontier:cracked_tuning_fork" + suffix);
        var recipe = recipes.getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> r.id().equals(fork)).findFirst().orElseThrow();
        for (var r : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!stations.owns(altar.station(), r, registries)) continue;
            h.assertTrue(stations.allows(altar.station(), r, registries)
                    && RecipeRack.layout(r.value(), altar) != null, "unworkable offering " + r.id());
            for (var other : List.of(StationAssignments.HAND, StationAssignments.STUMP, StationKind.WORKBENCH.id(),
                    StationKind.ENGINEERING_BENCH.id(), StationKind.GRAND_ASSEMBLY_TABLE.id(), StationKind.ARCANA_BENCH.id()))
                h.assertTrue(!stations.allows(other, r, registries), r.id() + " leaked to " + other);
        }

        var inputs = RecipeRack.ingredients(recipe.value());
        var layout = RecipeRack.layout(recipe.value(), altar);
        h.assertTrue(layout != null && inputs.size() == 6, "the first call should take six units");
        for (int i = 0; i < inputs.size(); i++) {
            int[] cell = layout.get(i);
            ItemStack here = altar.at(cell[0], cell[1]);
            ItemStack unit = inputs.get(i).getItems()[0];
            altar.setAt(cell[0], cell[1], unit.copyWithCount(here.getCount() + 1));
        }
        var fit = TrayWork.match(altar);
        h.assertTrue(fit != null && fit.holder().id().equals(fork) && TrayWork.strokesFor(altar, fit) == 2,
                "a bare altar binds the fork in two beats");
        ServerPlayer player = MockPlayers.join(h, "bell_caller");
        try {
            var output = recipe.value().getResultItem(registries).getItem();
            altar.craft(player, false);
            h.assertTrue(altar.items().stream().mapToInt(ItemStack::getCount).sum() == 6
                    && player.getInventory().countItem(output) == 0, "the first beat keeps all offerings");
            altar.craft(player, false);
            h.assertTrue(altar.gridEmpty() && player.getInventory().countItem(output) == 1,
                    "the second beat spends one set and gives one fork");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
