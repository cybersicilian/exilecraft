package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Radiation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.ExposureTable.Trigger;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #875: the line between a radiation source and a player counts its walls in the world: stone is one ordinary wall,
 * concrete (in {@code #exile_core:radiation_shielding} through {@code #c:concretes}) and water are dense, air is
 * nothing, and the source's own block never shields itself. The dose itself falls with the square of the distance
 * and halves through each wall, three times through shielding.
 *
 * <p>The dev run has no Oritech, so nothing is in {@code #exile_core:exposure/radioactive}; {@link #standIn} keeps every
 * number of the pack's radiating source and lets a shulker box (a block entity no other GameTest places) radiate.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RadiationGameTest {
    private static final GameProfile STANDER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a938"), "radiation_dose_test");
    /** The player's feet; the source sits three blocks off along z, the wall between at z 3. */
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    public static final BlockPos SOURCE = new BlockPos(1, 2, 4);
    public static final BlockPos WALL = new BlockPos(1, 2, 3);

    private RadiationGameTest() {}

    /**
     * The fuel ports' radiating source (exile/exposure/core.json, tag {@code exposure/radioactive}) as its data has it,
     * with shulker boxes radiating in the fuel port's place: the activity, radius and shielding are the data's own.
     * Other radiating sources (fuel_cycle.json's waste drums and RTGs, #2914) are left out: the tests' numbers are the
     * fuel port's.
     */
    public static Source standIn(GameTestHelper helper) {
        List<Source> ports = ExposureTable.INSTANCE.sources(Trigger.RADIATING).stream()
                .filter(src -> src.blocks().location().getPath().equals("exposure/radioactive"))
                .toList();
        helper.assertTrue(ports.size() == 1, "one radiating source on the fuel ports' tag, got " + ports.size());
        Source s = ports.get(0);
        return new Source(s.sickness(), s.trigger(), BlockTags.SHULKER_BOXES, s.radius(), s.amount(), s.underground(),
                s.protectedBy(), s.protection(), s.where(), s.items());
    }

    /** A player standing at {@link #AT} with a clear line to {@link #SOURCE} (nothing placed there yet). */
    public static ServerPlayer stander(GameTestHelper helper, GameProfile profile) {
        for (int z = 1; z <= 4; z++) {
            for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(1, y, z), Blocks.AIR);
        }
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), profile);
        BlockPos at = helper.absolutePos(AT);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    /** The dose the source block adds behind {@code wall}. */
    public static double doseOf(GameTestHelper helper, ServerPlayer player, Source s, Block wall) {
        return added(helper, wall, () -> RadiationDose.at(player, s));
    }

    /**
     * What the source block adds to a reading behind {@code wall}: the reading with it placed, less the reading
     * without (a neighbouring test's box may still stand within the radius).
     */
    public static double added(GameTestHelper helper, Block wall, DoubleSupplier reading) {
        helper.setBlock(WALL, wall);
        helper.setBlock(SOURCE, Blocks.AIR);
        double background = reading.getAsDouble();
        helper.setBlock(SOURCE, Blocks.SHULKER_BOX);
        return reading.getAsDouble() - background;
    }

    @GameTest(template = "empty")
    public static void theDoseFallsWithDistanceAndHalvesThroughWalls(GameTestHelper helper) {
        Source s = standIn(helper);
        ServerPlayer player = stander(helper, STANDER);
        double d2 = player.position().add(0, player.getBbHeight() * 0.6, 0)
                .distanceToSqr(Vec3.atCenterOf(helper.absolutePos(SOURCE)));
        double open = doseOf(helper, player, s, Blocks.AIR);
        close(helper, open, Radiation.dose(s.amount(), d2, 0, 0), "open air: activity over distance squared");
        close(helper, doseOf(helper, player, s, Blocks.STONE), open / 2, "a stone wall halves it");
        close(helper, doseOf(helper, player, s, Blocks.WHITE_CONCRETE), open / 8, "concrete thrice");
        helper.assertTrue(open < s.amount(), "three blocks off is less than standing on it");
        helper.succeed();
    }

    public static void close(GameTestHelper helper, double got, double want, String what) {
        helper.assertTrue(Math.abs(got - want) < 1e-9, what + ": want " + want + ", got " + got);
    }

    /** Walls between a player's spot at (1, 2, 1) and the source, as {ordinary, dense}. */
    private static int[] walls(GameTestHelper helper, BlockPos source) {
        Vec3 from = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        BlockPos src = helper.absolutePos(source);
        return RadiationDose.walls(helper.getLevel(), from, Vec3.atCenterOf(src), src);
    }

    @GameTest(template = "empty")
    public static void wallsOnTheLineOfSight(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 2, 5);
        helper.setBlock(source, Blocks.IRON_BLOCK);
        // The line runs past the 3x1x1 template, so clear it: neighbouring tests may have built there.
        for (int z = 1; z < 5; z++) helper.setBlock(new BlockPos(1, 2, z), Blocks.AIR);
        int[] open = walls(helper, source);
        helper.assertTrue(open[0] == 0 && open[1] == 0, "open air: no walls, got " + open[0] + "," + open[1]);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.STONE);
        int[] stone = walls(helper, source);
        helper.assertTrue(stone[0] == 1 && stone[1] == 0, "one stone wall, got " + stone[0] + "," + stone[1]);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.WHITE_CONCRETE);
        int[] concrete = walls(helper, source);
        helper.assertTrue(concrete[0] == 0 && concrete[1] == 1, "concrete shields, got " + concrete[0] + "," + concrete[1]);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.WATER);
        int[] water = walls(helper, source);
        helper.assertTrue(water[0] == 0 && water[1] == 1, "water shields, got " + water[0] + "," + water[1]);
        helper.succeed();
    }
}
