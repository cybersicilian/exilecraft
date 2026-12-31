package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Area;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.ExposureTable.Trigger;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1170, the Deep: the two {@code area} sources in exile/exposure/core.json squeeze breath and dose pressure sickness
 * under deep water, a band more every ten blocks, and twice over in the dark. A sealed room at depth holds air; a
 * flooded one doesn't; a light brought down lifts the dark band. The GameTest level's sea level is not the overworld's,
 * so each source's band is moved to start where the test stands ({@link #from}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DeepGameTest {
    private static final GameProfile DIVER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000d170"), "deep_diver_test");

    private DeepGameTest() {}

    /** The Deep's source: in the light ({@code dark} false) or only in the dark (light 7 or less). */
    private static Source deep(GameTestHelper helper, boolean dark) {
        Source found = ExposureTable.INSTANCE.sources(Trigger.AREA).stream()
                .filter(s -> s.where() != null && s.where().area().underwater() && s.sickness() == Sickness.PRESSURE_SICKNESS)
                .filter(s -> !s.where().pressureCurve())
                .filter(s -> (s.where().area().maxLight() < 15) == dark).findFirst().orElse(null);
        helper.assertTrue(found != null, (dark ? "a dark" : "a") + " Deep area source in the data");
        helper.assertTrue(found.where().area().band() > 0 && found.where().breath() > 0, "the Deep bands and squeezes");
        return found;
    }

    /** {@code s} with its first band {@code deeper} blocks above the feet at {@code at} (so the feet are that far into the Deep). */
    private static Source from(GameTestHelper helper, Source s, BlockPos at, int deeper) {
        int depth = helper.getLevel().getSeaLevel() - helper.absolutePos(at).getY();
        Area a = s.where().area();
        Area moved = new Area(a.minY(), a.maxY(), a.minLight(), a.maxLight(), a.minPollution(), a.storm(), a.shelter(),
                depth - deeper, a.band(), a.underwater());
        AreaExposure.Where w = s.where();
        return new Source(s.sickness(), s.trigger(), s.blocks(), s.radius(), s.amount(), s.underground(), s.protectedBy(),
                s.protection(), new AreaExposure.Where(w.biomes(), w.dimension(), moved, w.room(), w.breath(), w.sealedVehicles()), s.items());
    }

    private static ServerPlayer at(GameTestHelper helper, BlockPos rel) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), DIVER);
        BlockPos at = helper.absolutePos(rel);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        // FakePlayer.tick is empty. Sample the eyes after moving, before measuring the pressure drain.
        player.baseTick();
        player.setAirSupply(player.getMaxAirSupply());
        return player;
    }

    /** A stone box round {@code feet} two blocks tall inside, its inside {@code inside} (air: a sealed room). */
    private static void box(GameTestHelper helper, BlockPos feet, net.minecraft.world.level.block.Block inside) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) {
            boolean shell = dx != 0 || dz != 0 || dy == -1 || dy == 2;
            helper.setBlock(feet.offset(dx, dy, dz), shell ? Blocks.STONE : inside);
        }
    }

    /** The issue's test: deep water squeezes and doses a band at a time; a sealed room at the same depth holds air. */
    @GameTest(template = "empty")
    public static void aSealedRoomAtDepthHoldsAir(GameTestHelper helper) {
        BlockPos open = new BlockPos(1, 2, 1), room = new BlockPos(4, 2, 4);
        Source lit = deep(helper, false);
        Source s = from(helper, lit, open, lit.where().area().band());  // a band and a bit down: two bands
        Arena.inBiome(helper, Biomes.DEEP_OCEAN, 8, () -> {
            helper.setBlock(open, Blocks.WATER);
            helper.setBlock(open.above(), Blocks.WATER);
            ServerPlayer diver = at(helper, open);
            helper.assertTrue(diver.isEyeInFluid(FluidTags.WATER), "open water covers the diver's eyes");
            helper.assertTrue(AreaExposure.bands(diver, s) == 2, "two bands down, got " + AreaExposure.bands(diver, s));
            int air = diver.getAirSupply();
            AreaExposure.breathe(diver, s, 2);
            int squeezed = air - diver.getAirSupply();
            helper.assertTrue(squeezed == 2 * s.where().breath(), "two bands squeeze twice the breath, got " + squeezed);
            double before = ExileBody.data(diver).sicknesses().exposure(s.sickness());
            SicknessSources.expose(diver, s, s.amount() * 2);
            double dose = ExileBody.data(diver).sicknesses().exposure(s.sickness()) - before;
            helper.assertTrue(Math.abs(dose - 2 * s.amount()) < 1e-9, "a second's dose at two bands, got " + dose);

            box(helper, room, Blocks.AIR);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) helper.setBlock(room.offset(dx, 4, dz), Blocks.WATER);
            Source r = from(helper, lit, room, lit.where().area().band());
            ServerPlayer housed = at(helper, room);
            helper.assertFalse(housed.isEyeInFluid(FluidTags.WATER), "the room has air at eye level");
            helper.assertTrue(AreaExposure.bands(housed, r) == 0, "a sealed room at depth holds air");
            AreaExposure.breathe(housed, r, AreaExposure.bands(housed, r));
            helper.assertTrue(housed.getAirSupply() == housed.getMaxAirSupply(), "no breath squeezed in the room");

            box(helper, room, Blocks.WATER);
            housed.baseTick();
            helper.assertTrue(housed.isEyeInFluid(FluidTags.WATER), "flooding reaches the diver's eyes");
            helper.assertTrue(AreaExposure.bands(housed, r) == 2, "a flooded room is no diving bell");
        });
        helper.assertFalse(AreaExposure.in(at(helper, open), s), "no Deep outside deep water's biomes");
        helper.succeed();
    }

    /**
     * #1299, the sounding road: the depth meter's band (Tide's fork reads {@link AreaExposure#depthBand}) is the
     * Deep's band by depth alone, so it reads the same from a diving bell, where the Deep doesn't reach, as in the
     * water outside; outside the Deep's biomes it reads nothing.
     */
    @GameTest(template = "empty")
    public static void aSoundingReadsTheBandFromADivingBell(GameTestHelper helper) {
        BlockPos bell = new BlockPos(3, 2, 3);
        Source lit = deep(helper, false);
        Source s = from(helper, lit, bell, lit.where().area().band());  // two bands down
        Arena.inBiome(helper, Biomes.DEEP_OCEAN, 8, () -> {
            box(helper, bell, Blocks.AIR);
            ServerPlayer diver = at(helper, bell);
            helper.assertTrue(AreaExposure.bands(diver, s) == 0, "the bell holds air");
            int band = AreaExposure.depthBand(diver, List.of(s));
            helper.assertTrue(band == 2, "the sounding reads two bands from the bell, got " + band);
        });
        helper.assertTrue(AreaExposure.depthBand(at(helper, bell), List.of(s)) == 0, "no Deep outside its biomes");
        helper.succeed();
    }

    /**
     * The dark doubles the Deep: a shut water shaft is dark and doses again; a sea lantern in its wall lifts it. Light is
     * the light engine's, which catches up with a block change a few ticks later, so each look waits for it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLightBroughtDownLiftsTheDarkDeep(GameTestHelper helper) {
        BlockPos shaft = new BlockPos(2, 2, 2);
        Source dark = from(helper, deep(helper, true), shaft, 0);
        Runnable restore = Arena.paintBiome(helper, Biomes.DEEP_OCEAN, 8);
        box(helper, shaft, Blocks.WATER);
        helper.startSequence().thenIdle(LIGHT_TICKS).thenExecute(() -> {
            try {
                helper.assertTrue(AreaExposure.bands(at(helper, shaft), dark) == 1, "a shut, flooded shaft is the dark Deep");
                helper.setBlock(shaft.offset(1, 1, 0), Blocks.SEA_LANTERN);
            } catch (RuntimeException e) {
                restore.run();
                throw e;
            }
        }).thenIdle(LIGHT_TICKS).thenExecute(() -> {
            try {
                helper.assertTrue(AreaExposure.bands(at(helper, shaft), dark) == 0, "a sea lantern lifts the dark band");
            } finally {
                restore.run();
            }
        }).thenSucceed();
    }

    /** Ticks for the light engine to settle a few blocks' change. */
    private static final int LIGHT_TICKS = 5;
}
