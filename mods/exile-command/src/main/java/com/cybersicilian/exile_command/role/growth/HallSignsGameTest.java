package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class HallSignsGameTest {
    private HallSignsGameTest() {}

    private static CommonsTowns.View town(BlockPos centre) {
        return new CommonsTowns.View(UUID.randomUUID(), centre, "settler", new VillageGrowth.Needs(0, Set.of()),
                new Districts(), 1, 4);
    }

    @GameTest(template = "field", batch = "hall_signs")
    public static void arrowsTurnWithTheReader(GameTestHelper h) {
        String[] compass = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int[][] steps = {{0,-3}, {3,-3}, {3,0}, {3,3}, {0,3}, {-3,3}, {-3,0}, {-3,-3}};
        String[] arrows = {"↑↗→↘↓↙←↖", "←↖↑↗→↘↓↙", "↓↙←↖↑↗→↘", "→↘↓↙←↖↑↗"};
        Direction[] faces = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
        for (int i = 0; i < steps.length; i++) {
            BlockPos target = new BlockPos(steps[i][0], 2, steps[i][1]);
            for (int j = 0; j < faces.length; j++) {
                var b = HallSigns.bearing(BlockPos.ZERO, target, faces[j]);
                h.assertTrue(b.arrow().equals(arrows[j].substring(i, i + 1)) && b.compass().equals(compass[i])
                        && b.blocks() == (i % 2 == 0 ? 3 : 4), "wrong direction for " + compass[i] + " on " + faces[j]);
            }
        }
        h.succeed();
    }

    @GameTest(template = "field", batch = "hall_signs")
    public static void signsOnOldStreetsSurviveReload(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos centre = CensusFixtureGameTest.floor(h);
        var town = town(centre);
        Cells street = new Cells();
        for (int x = -4; x <= 4; x++) street.add(centre.getX() + x, centre.getZ());
        town.districts().restore(1, DistrictKind.ROAD, "", street, 1);
        var old = new TownBuilds();
        old.town(town.id()).census = centre.east(3).north();
        var lookup = level.registryAccess();
        var book = TownBuilds.load(old.save(new CompoundTag(), lookup), lookup);
        var t = book.town(town.id());
        var ground = LiveGround.surface(level, centre.getY());
        h.assertTrue(t.hallSigns.isEmpty() && HallSigns.lay(level, t, town, ground), "fit an older town");
        h.assertTrue(t.hallSigns.size() == 2, "post both ends of a short street");
        for (BlockPos p : t.hallSigns) {
            h.assertTrue(!p.equals(t.census) && Math.abs(p.getZ() - centre.getZ()) == 1, "stand beside the street");
            var sign = (SignBlockEntity) level.getBlockEntity(p);
            h.assertTrue(sign != null && sign.isWaxed() && sign.getFrontText().hasGlowingText()
                    && sign.getFrontText().getMessage(0, false).getString().equals("Town Hall")
                    && !sign.getFrontText().getMessage(1, false).equals(sign.getBackText().getMessage(1, false)),
                    "readable directions on both faces");
            h.assertTrue(TownFixtures.taken(t).contains(new Sites.Rect(p.getX(), p.getZ(), p.getX() + 1, p.getZ() + 1)),
                    "future buildings must leave the sign alone");
        }
        var reloaded = TownBuilds.load(book.save(new CompoundTag(), lookup), lookup).town(town.id());
        level.removeBlock(t.hallSigns.getFirst(), false);
        h.assertTrue(reloaded.hallSigns.equals(t.hallSigns) && !HallSigns.lay(level, reloaded, town, ground),
                "neither duplicate nor replace a removed post");
        h.succeed();
    }

    @GameTest(template = "field", batch = "hall_signs")
    public static void charterWithoutRoadsRetriesAndRespectsExistingBlocks(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos centre = CensusFixtureGameTest.floor(h);
        var town = town(centre);
        var t = new TownBuilds.Town();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-4, 0, -4), centre.offset(4, 0, 4))) {
            if (town.contains(p.getX(), p.getZ())) level.setBlockAndUpdate(p, Blocks.BARREL.defaultBlockState());
        }
        var ground = LiveGround.cavern(level, centre.getY());
        h.assertTrue(!HallSigns.lay(level, t, town, ground) && t.retryHallSigns > level.getGameTime(), "retry blocked ground");
        // A single gap between sampled positions, with standing room in front.
        BlockPos gap = centre.north(3).east();
        level.removeBlock(gap, false);
        t.retryHallSigns = 0;
        h.assertTrue(HallSigns.lay(level, t, town, ground) && t.hallSigns.getFirst().equals(gap)
                && level.getBlockState(centre.south(3)).is(Blocks.BARREL), "use only the free approach");
        var site = t.add(ExileCommand.id("norman/town_hall"), "a", centre.offset(-3, -1, -3), Rotation.CLOCKWISE_90);
        site.complete = true;
        h.assertTrue(HallSigns.destination(t, town).equals(centre.east(3)), "target the rotated door");
        h.succeed();
    }
}
