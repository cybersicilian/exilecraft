package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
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
}
