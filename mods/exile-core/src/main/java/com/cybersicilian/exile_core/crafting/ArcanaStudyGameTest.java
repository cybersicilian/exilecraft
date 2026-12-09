package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Arcana study (#1185): the room joins by tag around the Arcana bench (candles, a lectern, shelves); the bench is
 * its own hub, so a shelf at the far end of the study, past the bench's reach, lends to its rack, and the same shelf
 * beside a stump outside any study lends nothing. The bench owns the magic grid recipes its station file names: checked
 * on one that is installed (Botania's mana spreader or Iron's scroll forge), logged and passed when neither is.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ArcanaStudyGameTest {
    private ArcanaStudyGameTest() {}

    private static final BlockPos BENCH = new BlockPos(2, 1, 2);
    /** Past the bench's reach (4), up a stack of barrels standing on it. */
    private static final int FAR = 5;
    private static final String DOMAIN = "arcana";
    private static final ResourceLocation STATION = StationKind.ARCANA_BENCH.id();

    private static void bench(GameTestHelper h) {
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
    }

    @GameTest(template = "empty")
    public static void theStudyJoinsByTagAroundTheBench(GameTestHelper h) {
        bench(h);
        h.setBlock(BENCH.east(), Blocks.CANDLE);
        h.setBlock(BENCH.north(), Blocks.LECTERN);
        h.setBlock(BENCH.west(), Blocks.BOOKSHELF);
        h.setBlock(BENCH.west().west(), Blocks.BARREL);   // touches the bookshelf, not the bench
        Workshop.Layout room = WorkshopScanner.room(h.getLevel(), h.absolutePos(BENCH), DOMAIN);
        h.assertTrue(room.has("light") && room.has("lectern"), "candle and lectern join the study: " + room.kinds());
        h.assertTrue(room.has(WorkshopScanner.STORAGE), "a barrel through a bookshelf is a study shelf: " + room.kinds());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aStudysFarShelfLendsToTheBenchNotToAStump(GameTestHelper h) {
        bench(h);
        for (int y = 1; y <= FAR; y++) h.setBlock(BENCH.above(y), Blocks.BARREL);
        BlockPos far = h.absolutePos(BENCH.above(FAR));
        List<BlockPos> shelves = StationRooms.shelves(h.getLevel(), h.absolutePos(BENCH));
        h.assertTrue(shelves.contains(far), "the bench is its own hub: the far barrel is a study shelf: " + shelves);
        h.setBlock(BENCH, CraftingRegistry.STUMPS.get("oak").get());
        h.assertTrue(!StationRooms.shelves(h.getLevel(), h.absolutePos(BENCH)).contains(far),
                "a stump with no carpenter's table or bench is in no room");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theBenchOwnsMagicsGridRecipes(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        for (String id : List.of("botania:mana_spreader", "irons_spellbooks:scroll_forge")) {
            RecipeHolder<?> r = recipes.byKey(ResourceLocation.parse(id)).orElse(null);
            if (r == null) continue;
            var a = StationAssignments.INSTANCE.assign(r, h.getLevel().registryAccess());
            h.assertTrue(a.station().equals(STATION), id + " belongs to the Arcana bench, not " + a.station());
            h.assertTrue(!StationAssignments.INSTANCE.allows(StationAssignments.STUMP, r, h.getLevel().registryAccess()),
                    id + " is not made on a stump");
            h.succeed();
            return;
        }
        ExileCore.LOGGER.info("ArcanaStudyGameTest: neither Botania nor Iron's is loaded; the ownership case is skipped");
        h.succeed();
    }

    /** The Arcana ladder (#2130): the bench holds 4 places bare and 6 with a lectern and candles in its own study. */
    @GameTest(template = "empty", setupTicks = 1)
    public static void theBenchReadsTierTwoInItsStudy(GameTestHelper h) {
        BlockPos at = BenchTierGameTest.BENCH;
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            BenchTierGameTest.room(h);
            h.setBlock(at, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
            if (!(h.getBlockEntity(at) instanceof CraftingStumpBlockEntity bench)) throw new GameTestAssertException("no Arcana bench entity");
            BenchTierGameTest.expectPlaces(h, bench, 4, "a bare Arcana bench in its study");
            h.setBlock(at.east(), Blocks.CANDLE);
            BenchTierGameTest.expectPlaces(h, bench, 4, "candles without a lectern");
            h.setBlock(at.north(), Blocks.LECTERN);
            BenchTierGameTest.expectPlaces(h, bench, 6, "a lectern and candles in its study");
            h.setBlock(new BlockPos(1, 2, 1), CraftingRegistry.PREP_TABLE.get());
            BenchTierGameTest.expectPlaces(h, bench, 4, "a prep table makes the study a kitchen's too");
            h.succeed();
        });
    }

    /**
     * A magic recipe on the bench's tray (#2130): the first recipe the bench owns whose kinds fit its four places, laid a
     * stack per place, comes off only after its strokes. Logged and passed when no magic mod gives the bench one.
     */
    @GameTest(template = "empty")
    public static void aMagicRecipeIsWorkedOnTheTray(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        if (!(h.getBlockEntity(at) instanceof CraftingStumpBlockEntity bench)) throw new GameTestAssertException("no Arcana bench entity");
        var registries = h.getLevel().registryAccess();
        RecipeHolder<CraftingRecipe> pick = null;
        List<int[]> places = null;
        for (RecipeHolder<CraftingRecipe> r : h.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (r.value().isSpecial() || !(r.value() instanceof ShapedRecipe || r.value() instanceof ShapelessRecipe)) continue;
            if (!StationAssignments.INSTANCE.owns(STATION, r, registries) || TierWork.ring(r.value()) > 3) continue;
            if (RecipeSkills.INSTANCE.rule(r.id()) != null) continue;   // a skill-gated recipe would refuse a new mage
            List<int[]> lay = RecipeRack.layout(r.value(), bench);
            if (lay == null || RecipeRack.ingredients(r.value()).stream()
                    .anyMatch(i -> i.getItems().length == 0 || i.getItems()[0].getMaxStackSize() < 16)) continue;
            pick = r;
            places = lay;
            break;
        }
        if (pick == null) {
            ExileCore.LOGGER.info("ArcanaStudyGameTest: no magic recipe fits the bench's four places; the tray case is skipped");
            h.succeed();
            return;
        }
        List<Ingredient> ings = RecipeRack.ingredients(pick.value());
        for (int k = 0; k < ings.size(); k++) {
            int[] p = places.get(k);
            ItemStack here = bench.at(p[0], p[1]);
            if (here.isEmpty()) bench.setAt(p[0], p[1], ings.get(k).getItems()[0].copyWithCount(1));
            else bench.setAt(p[0], p[1], here.copyWithCount(here.getCount() + 1));
        }
        TrayWork.Fit fit = TrayWork.match(bench);
        if (fit == null) throw new GameTestAssertException("the tray doesn't read " + pick.id() + " from its places");
        ItemStack want = fit.holder().value().getResultItem(registries);
        ServerPlayer mage = MockPlayers.join(h, "apprentice_mage");
        try {
            int strokes = TrayWork.strokesFor(bench, fit);
            for (int s = 1; s < strokes; s++) {
                bench.craft(mage, false);
                h.assertTrue(count(mage, want) == 0, fit.holder().id() + " is not done after " + s + " of " + strokes + " strokes");
            }
            bench.craft(mage, false);
            h.assertTrue(count(mage, want) > 0, fit.holder().id() + " comes off the tray after " + strokes + " strokes");
            h.succeed();
        } finally {
            MockPlayers.leave(mage);
        }
    }

    private static int count(ServerPlayer p, ItemStack like) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(like.getItem())) n += s.getCount();
        return n;
    }
}
