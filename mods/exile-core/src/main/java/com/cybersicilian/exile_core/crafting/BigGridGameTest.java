package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Big grids (#700): a 6x6 {@code exile_core:shaped} recipe parses past vanilla's 3x3 limit, each ring goes to the
 * smallest grid station that fits it, and a placed workbench is a 4x4 station that starts on its 2x2.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BigGridGameTest {
    private BigGridGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void bigRecipesGoToBigStations(GameTestHelper h) {
        for (int ring = 4; ring <= 6; ring++) {
            GridShapedRecipe recipe = parse(h, ring);
            if (StationAssignments.ring(recipe) != ring) throw new GameTestAssertException("a " + ring + "x" + ring + " reads as ring " + StationAssignments.ring(recipe));
            RecipeHolder<GridShapedRecipe> holder = new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/ring" + ring), recipe);
            ResourceLocation at = StationAssignments.INSTANCE.assign(holder, h.getLevel().registryAccess()).station();
            ResourceLocation want = StationKind.forRing(ring).id();
            if (!at.equals(want)) throw new GameTestAssertException("ring " + ring + " went to " + at + ", expected " + want);
            if (StationAssignments.INSTANCE.allows(StationAssignments.STUMP, holder, h.getLevel().registryAccess())) {
                throw new GameTestAssertException("the stump must not make a ring " + ring + " recipe");
            }
            if (recipe.canCraftInDimensions(3, 3)) throw new GameTestAssertException("a vanilla 3x3 menu would fit ring " + ring);
        }
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.WORKBENCH).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity bench)) throw new GameTestAssertException("no workbench entity");
        if (bench.size() != 4 || !bench.owns(1, 1) || bench.owns(2, 2) || bench.grid().ringCap() != 4) {
            throw new GameTestAssertException("a new workbench should be a 4x4 station inlaid on its 2x2");
        }
        h.succeed();
    }

    /** A ring 4 cell asks for the station's skill at 20 (#723): a new player is refused, a creative one is not. */
    @GameTest(template = "stockpile_ground")
    public static void ringFourAsksForSkill(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.WORKBENCH).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity bench)) throw new GameTestAssertException("no workbench entity");
        net.minecraft.server.level.ServerPlayer p = com.cybersicilian.exile_core.api.MockPlayers.join(h, "apprentice");
        try {
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            bench.buy(p, 2, 0);   // ring 3, so ring 4 can touch it
            if (!bench.owns(2, 0)) throw new GameTestAssertException("a creative player inlays a ring 3 cell");
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            bench.buy(p, 3, 0);
            if (bench.owns(3, 0)) throw new GameTestAssertException("a ring 4 cell must refuse a player below Construction 20");
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            bench.buy(p, 3, 0);
            if (!bench.owns(3, 0)) throw new GameTestAssertException("a creative player inlays a ring 4 cell");
            h.succeed();
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(p);
        }
    }

    /** An n x n recipe of sticks around a plank: the shape is what's tested, not the items. */
    private static GridShapedRecipe parse(GameTestHelper h, int n) {
        StringBuilder rows = new StringBuilder();
        for (int r = 0; r < n; r++) {
            if (r > 0) rows.append(',');
            rows.append('"').append(r == n / 2 ? "S".repeat(n - 1) + "P" : "S".repeat(n)).append('"');
        }
        String json = "{\"type\":\"exile_core:shaped\",\"pattern\":[" + rows + "],\"key\":{\"S\":{\"item\":\"minecraft:stick\"},"
                + "\"P\":{\"item\":\"minecraft:oak_planks\"}},\"result\":{\"id\":\"minecraft:stick\",\"count\":1}}";
        return CraftingRegistry.GRID_SHAPED.get().codec().codec()
                .parse(RegistryOps.create(JsonOps.INSTANCE, h.getLevel().registryAccess()), JsonParser.parseString(json))
                .getOrThrow(e -> new GameTestAssertException("a " + n + "x" + n + " shaped recipe did not parse: " + e));
    }
}
