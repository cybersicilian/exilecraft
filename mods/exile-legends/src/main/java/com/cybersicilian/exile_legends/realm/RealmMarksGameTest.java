package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The realms' marks in the world (#1420): where a road's stones fall, the stone itself, and a banner in a house's arms. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RealmMarksGameTest {
    /** A road enters a new land at each change of land; unsurveyed stretches between are passed over. */
    @GameTest(template = "empty")
    public static void stonesFallWhereTheLandChanges(GameTestHelper h) {
        h.assertTrue(RealmMarks.crossings(Arrays.asList("a", "a", "b", "b", "c")).equals(List.of(2, 4)), "two crossings");
        h.assertTrue(RealmMarks.crossings(Arrays.asList(null, "a", null, null, "a", "b")).equals(List.of(5)),
                "a gap in one land is no crossing");
        h.assertTrue(RealmMarks.crossings(Arrays.asList("a", null, "b")).equals(List.of(2)), "a crossing over a gap");
        h.assertTrue(RealmMarks.crossings(Arrays.asList("a", "a")).isEmpty(), "one land, no stone");
        h.succeed();
    }

    /** The stone is a chiseled block with a waxed sign toward the road that names both lands. */
    @GameTest(template = "empty")
    public static void aStoneNamesBothLands(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        h.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        // The runner's barrier wall round the one-block template stands where the sign goes, and a sign is set only
        // in a cell it can replace (as a banner is not: aBannerWearsTheArms).
        h.setBlock(new BlockPos(1, 2, 0), Blocks.AIR);
        RealmMarks.stone(h.getLevel(), at, Direction.NORTH, "Wellford", "Saltmarsh");
        h.assertTrue(h.getLevel().getBlockState(at).is(Blocks.CHISELED_STONE_BRICKS), "the stone stands");
        h.assertTrue(h.getLevel().getBlockEntity(at.north()) instanceof SignBlockEntity sign && sign.isWaxed()
                && sign.getFrontText().getMessage(0, false).getString().equals("Wellford")
                && sign.getFrontText().getMessage(2, false).getString().equals("Saltmarsh"), "its sign names both lands");
        h.succeed();
    }

    /** A banner hangs in the arms' field colour and carries the charge's patterns. */
    @GameTest(template = "empty")
    public static void aBannerWearsTheArms(GameTestHelper h) {
        BlockPos wall = new BlockPos(1, 2, 1);
        h.setBlock(wall, Blocks.STONE);
        BlockPos at = h.absolutePos(wall.north());
        RealmMarks.hang(h.getLevel(), at, Direction.NORTH, new Arms(14, 0, Arms.Division.QUARTERLY));
        h.assertTrue(h.getLevel().getBlockState(at).is(Blocks.RED_WALL_BANNER), "red cloth for a red field");
        h.assertTrue(h.getLevel().getBlockEntity(at) instanceof BannerBlockEntity b
                && b.getPatterns().layers().size() == 2,
                "two squares for a quartered charge");
        h.succeed();
    }
}
