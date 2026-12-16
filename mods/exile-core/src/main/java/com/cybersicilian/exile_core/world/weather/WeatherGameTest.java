package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Exposure;
import com.cybersicilian.exile.rules.weather.Flood;
import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile.rules.weather.Wildfire;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless checks for the weather hazards. Each test swaps in a {@link Sky.Source} of its own and puts the real one
 * back, so they run in their own batch, one at a time, never beside the campfire and drying-rack tests.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WeatherGameTest {
    private static final String BATCH = "exile_weather";
    /** FakePlayerFactory caches one player per profile, and a batch's tests run side by side: one profile each. */
    private static final GameProfile BLIZZARD_WALKER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-0000000e7a11"), "weather_test_snow");
    private static final GameProfile SAND_WALKER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-0000000e7a12"), "weather_test_sand");

    private WeatherGameTest() {}

    /** A sky with fixed storms and wind, and no rain unless a storm says so. */
    record FixedSky(List<Storm> storms, Vec3 wind) implements Sky.Source {
        @Override public boolean precipitating(Level level, BlockPos pos) {
            return storms.stream().anyMatch(s -> s.precipitating() && s.covers(pos.getX() + 0.5, pos.getZ() + 0.5));
        }
        @Override public Vec3 wind(Level level, BlockPos pos) { return wind; }
        @Override public List<Storm> storms(Level level, BlockPos pos, double radius) { return storms; }
        @Override public void summonThunder(ServerLevel level, BlockPos pos) {}
        @Override public void summonRain(ServerLevel level, BlockPos pos, int ticks) {}
        @Override public void clearStorms(ServerLevel level, BlockPos pos) {}
    }

    private static Storm over(GameTestHelper h, Storm.Kind kind, double intensity) {
        BlockPos c = h.absolutePos(BlockPos.ZERO);
        return new Storm(99, kind, -1, c.getX(), c.getZ(), 64, 0, 0, kind != Storm.Kind.SANDSTORM, intensity);
    }

    /** Runs {@code body} under {@code sky}, then puts the real sky back. */
    private static void under(Sky.Source sky, Runnable body) {
        Sky.Source real = Sky.source();
        Sky.install(sky);
        try {
            body.run();
        } finally {
            Sky.install(real);
        }
    }

    /** Air over x0..x1, z0..z1 from relative y0 up eight blocks. */
    private static void clearAbove(GameTestHelper h, int x0, int x1, int z0, int z1, int y0) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y < y0 + 8; y++) {
            h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
    }

    private static ServerPlayer walker(GameTestHelper h, GameProfile who, BlockPos rel) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), who);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(rel));
        p.moveTo(at.x, at.y, at.z);
        for (EquipmentSlot s : EquipmentSlot.values()) p.setItemSlot(s, ItemStack.EMPTY);
        p.setTicksFrozen(0);
        return p;
    }

    /** A wind-driven front lights the dry grass downwind of it, and none past a stone firebreak. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aWildfireRunsDownwindAndStopsAtAFirebreak(GameTestHelper h) {
        // The "empty" template is tiny, so blocks an earlier batch left round it are cleared first.
        clearAbove(h, -2, 2, -2, 2, 2);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            h.setBlock(new BlockPos(x, 0, z), x < 2 ? Blocks.GRASS_BLOCK : Blocks.STONE);
            h.setBlock(new BlockPos(x, 1, z), x < 2 ? Blocks.SHORT_GRASS : Blocks.AIR);
        }
        ServerLevel level = h.getLevel();
        Wildfire.Config c = new Wildfire.Config(3, 0.5, 0.8, 40, 90, 24, 3, 4, 4);
        Wildfires.Front f = new Wildfires.Front(h.absolutePos(BlockPos.ZERO).getX() - 1.5, h.absolutePos(BlockPos.ZERO).getZ() + 0.5);
        under(new FixedSky(List.of(), new Vec3(1, 0, 0)), () -> Wildfires.step(level, f, c));
        int fires = 0;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            boolean fire = level.getBlockState(h.absolutePos(new BlockPos(x, 1, z))).getBlock() instanceof BaseFireBlock;
            if (fire && x >= 2) { h.fail("Fire crossed the stone firebreak at x=" + x); return; }
            if (fire) fires++;
        }
        if (f.lit == 0 || fires == 0) {
            BlockPos probe = h.absolutePos(new BlockPos(0, 1, 0));
            h.fail("The front lit nothing in dry grass downwind (lit " + f.lit + ", fires " + fires + ", steps " + f.steps
                    + ", surface y " + Wildfires.surface(level, probe.getX(), probe.getZ()).getY() + " vs " + probe.getY()
                    + ", " + level.getBlockState(probe) + ")");
        }
        else h.succeed();
    }

    /** Rain on a front puts it out at once. */
    @GameTest(template = "empty", batch = BATCH)
    public static void rainPutsAWildfireOut(GameTestHelper h) {
        h.setBlock(BlockPos.ZERO, Blocks.GRASS_BLOCK);
        BlockPos c = h.absolutePos(BlockPos.ZERO);
        Wildfires.Front f = new Wildfires.Front(c.getX() + 0.5, c.getZ() + 0.5);
        boolean[] alive = {true};
        under(new FixedSky(List.of(over(h, Storm.Kind.THUNDER, 1)), Vec3.ZERO),
                () -> alive[0] = Wildfires.step(h.getLevel(), f, Wildfire.Config.DEFAULT));
        if (alive[0]) h.fail("A front kept burning in the rain");
        else h.succeed();
    }

    /** Floodwater spreads from a pool over its low bank up to the new level, then drains to exactly what was there. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aFloodRisesOverTheBankAndDrainsAway(GameTestHelper h) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            h.setBlock(new BlockPos(x, 1, z), Math.abs(x) <= 1 && Math.abs(z) <= 1 ? Blocks.WATER : Blocks.DIRT);
            h.setBlock(new BlockPos(x, 2, z), Math.abs(x) == 3 || Math.abs(z) == 3 ? Blocks.STONE : Blocks.AIR);
        }
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(-3, 0, -3));
        Flood.Config c = new Flood.Config(7, 2_400, 2, 200, 3_000, 0.25);
        WeatherSaved.FloodCell cell = new WeatherSaved.FloodCell();
        cell.base = h.absolutePos(new BlockPos(0, 1, 0)).getY();
        Floods.fill(level, cell, origin.getX(), origin.getZ(), c, cell.base + 1);
        // Inside the stone rim, the 5x5 above the pool and its bank fills: 25 sources.
        if (cell.placed.size() != 25) { h.fail("Flood placed " + cell.placed.size() + " sources, expected 25"); return; }
        if (!level.getBlockState(h.absolutePos(new BlockPos(2, 2, 2))).is(Blocks.WATER)) { h.fail("The bank did not flood"); return; }
        Floods.drain(level, cell);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (!level.getBlockState(h.absolutePos(new BlockPos(x, 2, z))).isAir()) { h.fail("Floodwater stayed at " + x + "," + z); return; }
        }
        if (!level.getBlockState(h.absolutePos(new BlockPos(0, 1, 0))).is(Blocks.WATER)) h.fail("Draining took the river's own water");
        else if (cell.rise != 0 || !cell.placed.isEmpty()) h.fail("A drained cell still counts as flooded");
        else h.succeed();
    }

    /** A full blizzard caps frost at fully frozen; leather keeps it off; a roof keeps it off (once its shade is lit). */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 400)
    public static void aBlizzardChillsUnlessYouAreWarmOrSheltered(GameTestHelper h) {
        ServerPlayer p = walker(h, BLIZZARD_WALKER, new BlockPos(0, 1, 0));
        Exposure.Config c = Exposure.Config.DEFAULT;
        FixedSky blizzard = new FixedSky(List.of(over(h, Storm.Kind.SNOWSTORM, 1)), Vec3.ZERO);
        int[] caps = new int[3];
        under(blizzard, () -> {
            WeatherHazards.whiteout(p, c);
            caps[0] = WeatherHazards.frostCap(p);
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            WeatherHazards.whiteout(p, c);
            caps[1] = WeatherHazards.frostCap(p);
            p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        });
        if (caps[0] != Exposure.FULLY_FROZEN) { h.fail("Out in a full blizzard the frost cap was " + caps[0]); return; }
        if (caps[1] != 0) { h.fail("Leather did not keep the cold off (" + caps[1] + ")"); return; }
        // Open sky is read from sky light, which the light engine updates over the next ticks (more of them when the
        // machine is busy): ask again each tick until the roof's shade is lit.
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) h.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
        h.succeedWhen(() -> {
            Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 1, 0)));
            p.moveTo(at.x, at.y, at.z);
            under(blizzard, () -> {
                WeatherHazards.whiteout(p, c);
                caps[2] = WeatherHazards.frostCap(p);
            });
            WeatherHazards.forget(p.getUUID());
            h.assertTrue(caps[2] == 0, "A roof did not keep the cold off (" + caps[2] + ", sky light "
                    + h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, p.blockPosition().above()) + ")");
        });
    }

    /** A sandstorm wears worn armour. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aSandstormWearsArmour(GameTestHelper h) {
        ServerPlayer p = walker(h, SAND_WALKER, new BlockPos(0, 1, 0));
        ItemStack boots = new ItemStack(Items.IRON_BOOTS);
        p.setItemSlot(EquipmentSlot.FEET, boots);
        WeatherHazards.scour(p, Exposure.Config.DEFAULT);
        if (p.getItemBySlot(EquipmentSlot.FEET).getDamageValue() < 1) h.fail("Grit did not wear the boots");
        else h.succeed();
    }

    /** Heavy rain over a column is "pouring"; a shower and a dry sky aren't. */
    @GameTest(template = "empty", batch = BATCH)
    public static void onlyAStormPours(GameTestHelper h) {
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        boolean[] r = new boolean[3];
        under(new FixedSky(List.of(over(h, Storm.Kind.THUNDER, 1)), Vec3.ZERO), () -> r[0] = Sky.pouring(h.getLevel(), at));
        under(new FixedSky(List.of(over(h, Storm.Kind.RAIN, 1)), Vec3.ZERO), () -> r[1] = Sky.pouring(h.getLevel(), at));
        under(new FixedSky(List.of(), Vec3.ZERO), () -> r[2] = Sky.pouring(h.getLevel(), at));
        if (!r[0]) h.fail("A thunderstorm did not pour");
        else if (r[1] || r[2]) h.fail("A shower or a clear sky poured");
        else h.succeed();
    }

    /** With a local engine, vanilla's per-block rain and the weather_check condition follow the storm overhead (#481). */
    @GameTest(template = "empty", batch = BATCH)
    public static void vanillaRainFollowsTheStorm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos open = h.absolutePos(new BlockPos(0, 1, 0)), roofed = h.absolutePos(new BlockPos(2, 1, 0));
        clearAbove(h, -1, 3, -1, 1, 1);
        h.setBlock(new BlockPos(2, 3, 0), Blocks.STONE);
        // canSeeSky reads sky light, which the light engine settles over the next ticks.
        h.runAfterDelay(20, () -> {
            boolean[] r = new boolean[5];
            under(new FixedSky(List.of(over(h, Storm.Kind.THUNDER, 1)), Vec3.ZERO), () -> {
                r[0] = level.isRainingAt(open);
                r[1] = level.isRainingAt(roofed);
                r[2] = Boolean.TRUE.equals(Sky.weatherCheck(java.util.Optional.of(true), java.util.Optional.of(true), level, open));
            });
            under(new FixedSky(List.of(), Vec3.ZERO), () -> {
                r[3] = level.isRainingAt(open);
                r[4] = Boolean.TRUE.equals(Sky.weatherCheck(java.util.Optional.empty(), java.util.Optional.of(true), level, open));
            });
            String why = " (sees sky " + level.canSeeSky(open) + ", heightmap y "
                    + level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, open).getY()
                    + " vs " + open.getY() + ", precipitation " + level.getBiome(open).value().getPrecipitationAt(open)
                    + ", biome rains " + level.getBiome(open).value().hasPrecipitation() + ")";
            if (!r[0]) h.fail("isRainingAt was false under a thunderstorm" + why);
            else if (r[1]) h.fail("isRainingAt was true under a roof");
            else if (!r[2]) h.fail("weather_check (rain, thunder) failed under a thunderstorm");
            else if (r[3]) h.fail("isRainingAt was true under a clear local sky");
            else if (r[4]) h.fail("weather_check (thunder) passed under a clear local sky");
            else h.succeed();
        });
    }
}
