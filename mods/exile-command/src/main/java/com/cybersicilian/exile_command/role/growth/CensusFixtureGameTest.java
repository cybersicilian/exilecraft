package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CensusFixtureGameTest {
    private CensusFixtureGameTest() {}

    private static CommonsTowns.View town(BlockPos hall) {
        return new CommonsTowns.View(UUID.randomUUID(), hall, "settler", new VillageGrowth.Needs(0, Set.of()),
                new Districts(), 1, 4);
    }

    private static Block board() {
        // The command-only dev server has Commons but no Legends.
        return BuiltInRegistries.BLOCK.getOptional(CensusFixture.BOARD).orElse(Blocks.CHISELED_BOOKSHELF);
    }

    private static BlockPos floor(GameTestHelper h) {
        Arena.forceLoad(h, new BlockPos(-5, 0, -5), new BlockPos(15, 7, 15));
        for (int x = 0; x <= 10; x++) for (int z = 0; z <= 10; z++) {
            h.setBlock(x, 2, z, Blocks.STONE);
            for (int y = 3; y <= 6; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
        return h.absolutePos(new BlockPos(5, 3, 5));
    }

    @GameTest(template = "field", batch = "census_fixtures")
    public static void preCensusSaveGetsOneBoardAndKeepsItsOtherFixtures(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos centre = floor(h);
        var town = town(centre);
        var old = new TownBuilds();
        var original = old.town(town.id());
        original.board = centre.north(4);
        original.yard = centre.south(8);
        CompoundTag save = old.save(new CompoundTag(), level.registryAccess());
        var book = TownBuilds.load(save, level.registryAccess());
        var t = book.town(town.id());
        h.assertTrue(t.census == null, "old save has no board marker");
        level.setBlockAndUpdate(centre, CommonsRegistries.TOWN_LEDGER.get().defaultBlockState());
        level.setBlockAndUpdate(centre.east(), Blocks.BARREL.defaultBlockState());
        Block block = board();
        boolean laid = BuiltInRegistries.BLOCK.getOptional(CensusFixture.BOARD).isPresent()
                ? TownFixtures.lay(level, t, town, LiveGround.of(level, town))
                : CensusFixture.lay(level, t, town, block);
        h.assertTrue(laid && centre.west().equals(t.census), "use the free side of the ledger");
        h.assertTrue(level.getBlockState(centre.west()).is(block) && level.getBlockState(centre.east()).is(Blocks.BARREL),
                "stand on the floor without replacing the barrel");
        h.assertTrue(TownFixtures.taken(t).contains(new Sites.Rect(centre.getX() - 1, centre.getZ(), centre.getX(),
                centre.getZ() + 1)), "future lots must reserve the stand");
        var reloaded = TownBuilds.load(book.save(new CompoundTag(), level.registryAccess()), level.registryAccess()).town(town.id());
        h.assertTrue(t.census.equals(reloaded.census) && original.board.equals(reloaded.board)
                && original.yard.equals(reloaded.yard), "all three fixtures must survive reload");
        level.removeBlock(t.census, false);
        h.assertTrue(!CensusFixture.lay(level, reloaded, town, block), "a removed board must not respawn");
        h.succeed();
    }

    @GameTest(template = "field", batch = "census_fixtures")
    public static void adoptAnExistingBoardAndRetryBlockedGround(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos centre = floor(h);
        var town = town(centre);
        var t = new TownBuilds.Town();
        Block block = board();
        BlockPos existing = centre.south(3);
        level.setBlockAndUpdate(existing, block.defaultBlockState());
        h.assertTrue(CensusFixture.lay(level, t, town, block) && existing.equals(t.census), "adopt the existing board");
        h.assertTrue(!CensusFixture.lay(level, t, town, block), "repeat visits must do no work");
        var fresh = new TownBuilds.Town();
        for (int y = 2; y <= 6; y++) for (int x = 0; x <= 10; x++) for (int z = 0; z <= 10; z++)
            h.setBlock(x, y, z, Blocks.STONE);
        h.assertTrue(!CensusFixture.lay(level, fresh, town, block) && fresh.census == null, "blocked hall stays pending");
        floor(h);
        h.assertTrue(CensusFixture.lay(level, fresh, town, block) && level.getBlockState(fresh.census).is(block),
                "a charter without a separate desk gets its board once space opens");
        h.succeed();
    }

    @GameTest(template = "field", batch = "census_fixtures")
    public static void aSeparateRotatedTownHallTakesPriority(GameTestHelper h) {
        var town = town(h.absolutePos(new BlockPos(5, 3, 5)));
        var t = new TownBuilds.Town();
        var site = t.add(ExileCommand.id("norman/town_hall"), "a", town.hall().offset(-3, -1, -3), Rotation.CLOCKWISE_90);
        site.complete = true;
        h.assertTrue(town.hall().west(2).equals(CensusFixture.anchor(t, town)), "use the rotated room's ledger point");
        h.succeed();
    }
}
