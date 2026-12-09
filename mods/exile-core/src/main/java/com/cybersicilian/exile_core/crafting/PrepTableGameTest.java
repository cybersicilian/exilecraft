package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.kitchen.Handwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Prep Table (#709): it owns a cooked dish's grid recipe, so a dish worked on its tray (#2129: a bill of materials,
 * finished with strokes) is stamped and trains Cooking while a stump given the same layout makes nothing; a hand tool's
 * strokes on a tray place turn the ingredient into its worked form after the recipe's count (wheat to flour under the
 * pestle, when Create's flour is in the pack); and the kitchen around it raises its tier.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PrepTableGameTest {
    private static final ResourceLocation STEW = ResourceLocation.withDefaultNamespace("mushroom_stew");

    private PrepTableGameTest() {}

    @GameTest(template = "empty")
    public static void aDishIsMadeAtThePrepTableOnly(GameTestHelper h) {
        RecipeHolder<?> stew = h.getLevel().getRecipeManager().byKey(STEW).orElse(null);
        h.assertTrue(stew != null, "mushroom stew has a recipe");
        var registries = h.getLevel().registryAccess();
        h.assertTrue(StationAssignments.INSTANCE.assign(stew, registries).station().equals(StationAssignments.PREP),
                "a cooked dish belongs to the Prep Table");
        h.assertFalse(StationAssignments.INSTANCE.allows(StationAssignments.STUMP, stew, registries), "the stump doesn't make it");

        ServerPlayer cook = MockPlayers.join(h, "line_cook");
        try {
            CraftingStumpBlockEntity prep = place(h, new BlockPos(1, 1, 1), CraftingRegistry.PREP_TABLE.get());
            BenchTierGameTest.expectPlaces(h, prep, 6, "a bare prep table's tray (#2129)");
            lay(prep);
            long before = ExileXp.of(cook).xp(Skill.COOKING);
            prep.craft(cook, false);   // tier 1 works two units a stroke: the stew's three take two strokes
            h.assertTrue(find(cook, Items.MUSHROOM_STEW).isEmpty(), "one stroke doesn't finish the stew");
            prep.craft(cook, false);
            ItemStack made = find(cook, Items.MUSHROOM_STEW);
            h.assertTrue(!made.isEmpty(), "the Prep Table made the stew");
            h.assertTrue(made.has(ExileFood.STAMP.get()), "the stew is stamped");
            h.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) > before, "the stew trained Cooking");

            CraftingStumpBlockEntity stump = place(h, new BlockPos(3, 1, 1), CraftingRegistry.STUMPS.values().iterator().next().get());
            lay(stump);
            int stews = made.getCount();
            stump.craft(cook, false);
            h.assertTrue(find(cook, Items.MUSHROOM_STEW).getCount() == stews, "the stump refuses the dish");
            h.assertFalse(stump.at(owned(stump).get(0)[0], owned(stump).get(0)[1]).isEmpty(), "the stump keeps its layout");

            grind(h, cook, place(h, new BlockPos(5, 1, 1), CraftingRegistry.PREP_TABLE.get()));
            h.succeed();
        } finally {
            MockPlayers.leave(cook);
        }
    }

    /**
     * The kitchen's ladder (#2129): a prep table holds 6 places bare, 9 with a fire touching it in its own kitchen, 12
     * with the Cook's Table there too (tier 3), and falls back to 6 when the room opens.
     */
    @GameTest(template = "empty", setupTicks = 1)
    public static void aFireInItsKitchenRaisesThePrepTable(GameTestHelper h) {
        BlockPos at = BenchTierGameTest.BENCH;
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            BenchTierGameTest.room(h);
            CraftingStumpBlockEntity prep = place(h, at, CraftingRegistry.PREP_TABLE.get());
            BenchTierGameTest.expectPlaces(h, prep, 6, "a bare prep table in its kitchen");
            h.setBlock(at.east(), net.minecraft.world.level.block.Blocks.CAMPFIRE);
            BenchTierGameTest.expectPlaces(h, prep, 9, "a prep table with a fire in its kitchen");
            h.setBlock(at.west(), com.cybersicilian.exile_core.food.ExileFood.COOKS_TABLE.get());
            BenchTierGameTest.expectPlaces(h, prep, 12, "a prep table with a fire and the Cook's Table in its kitchen");
            h.setBlock(new BlockPos(3, 2, 0), net.minecraft.world.level.block.Blocks.AIR);   // the door out: no longer enclosed
            h.setBlock(new BlockPos(3, 3, 0), net.minecraft.world.level.block.Blocks.AIR);
            BenchTierGameTest.expectPlaces(h, prep, 6, "a prep table with a fire in the open");
            h.succeed();
        });
    }

    /** Wheat under the pestle: flour only on the recipe's last stroke. Skipped when the flour's mod is missing. */
    private static void grind(GameTestHelper h, ServerPlayer cook, CraftingStumpBlockEntity prep) {
        Handwork.Recipe flour = Handwork.INSTANCE.all().stream()
                .filter(r -> new ItemStack(AlchemyRegistry.MORTAR.get()).is(r.tool()) && r.inputTag() != null && new ItemStack(Items.WHEAT).is(r.inputTag()))
                .findFirst().orElse(null);
        if (flour == null) return;
        int[] cell = owned(prep).get(0);
        prep.setAt(cell[0], cell[1], new ItemStack(Items.WHEAT));
        ItemStack pestle = new ItemStack(AlchemyRegistry.MORTAR.get());
        for (int i = 1; i < flour.strokes(); i++) {
            Handwork.work(cook, prep, pestle, cell[0], cell[1]);
            h.assertTrue(prep.at(cell[0], cell[1]).is(Items.WHEAT), "still wheat after " + i + " strokes");
        }
        Handwork.work(cook, prep, pestle, cell[0], cell[1]);
        h.assertTrue(prep.at(cell[0], cell[1]).is(flour.output()), "flour after " + flour.strokes() + " strokes");
    }

    private static CraftingStumpBlockEntity place(GameTestHelper h, BlockPos pos, net.minecraft.world.level.block.Block block) {
        h.setBlock(pos, block);
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity be)) throw new net.minecraft.gametest.framework.GameTestAssertException("no grid at " + pos);
        return be;
    }

    /** The stew's three ingredients on the first three owned cells. */
    private static void lay(CraftingStumpBlockEntity be) {
        List<int[]> cells = owned(be);
        be.setAt(cells.get(0)[0], cells.get(0)[1], new ItemStack(Items.BROWN_MUSHROOM));
        be.setAt(cells.get(1)[0], cells.get(1)[1], new ItemStack(Items.RED_MUSHROOM));
        be.setAt(cells.get(2)[0], cells.get(2)[1], new ItemStack(Items.BOWL));
    }

    private static List<int[]> owned(CraftingStumpBlockEntity be) {
        List<int[]> out = new ArrayList<>();
        for (int r = 0; r < be.size(); r++) for (int c = 0; c < be.size(); c++) if (be.owns(r, c)) out.add(new int[] {r, c});
        return out;
    }

    private static ItemStack find(ServerPlayer p, net.minecraft.world.item.Item item) {
        for (ItemStack s : p.getInventory().items) if (s.is(item)) return s;
        return ItemStack.EMPTY;
    }
}
