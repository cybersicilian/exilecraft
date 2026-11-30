package com.cybersicilian.exile_core.compat.weather2;

import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import weather2.weathersystem.WeatherManagerServer;
import weather2.weathersystem.storm.StormObject;

/**
 * Checks against the real Weather, Storms &amp; Tornadoes (run with {@code -PwithWeather2}): Core's sky sees a storm it
 * summons, and a funnel near the Foundry is held to its ring's cap. Registered only by {@code Weather2Compat}, when
 * WS&amp;T is loaded: no {@code @GameTestHolder}, because NeoForge loads every holder class it finds, and this one
 * can't load without WS&amp;T (it broke every other mod's GameTest run). The namespace is on each test instead.
 */
@PrefixGameTestTemplate(false)
public final class Weather2GameTest {
    private Weather2GameTest() {}

    /** A summoned thunderstorm is a thunderstorm to Core's sky, over the spot, and it clears again. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_weather2")
    public static void aSummonedThunderstormIsThunderToTheSky(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        Sky.summonThunder(level, at);
        boolean thunder = Sky.thunderingAt(level, at);
        boolean listed = Sky.storms(level, at, 64).stream().anyMatch(s -> s.kind() == Storm.Kind.THUNDER);
        Sky.clearStorms(level, at);
        boolean cleared = !Sky.thunderingAt(level, at);
        if (!listed) h.fail("The summoned storm is not among the sky's storms");
        else if (!thunder) h.fail("Core's sky does not see thunder under the summoned storm");
        else if (!cleared) h.fail("Clearing the storms left thunder over the spot");
        else h.succeed();
    }

    /** An F4 funnel 100 blocks from the Foundry (the Wake: F0 at most) is held back a stage and capped. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_weather2")
    public static void aFunnelNearTheFoundryIsHeldToItsRingsCap(GameTestHelper h) {
        WeatherManagerServer wm = Weather2Sky.manager(h.getLevel());
        if (wm == null) { h.fail("No WS&T weather manager for the test world"); return; }
        StormObject so = new StormObject(wm);
        so.setupStorm(null);
        so.initPositions(new Vec3(100, StormObject.layers.get(so.layer), 100));
        so.levelCurIntensityStage = Weather2Sky.FUNNEL_STAGE + 4;
        so.levelStormIntensityMax = Weather2Sky.FUNNEL_STAGE + 5;
        wm.addStormObject(so);
        int held = Weather2Compat.capFunnels(wm);
        int stage = so.levelCurIntensityStage, max = so.levelStormIntensityMax;
        wm.removeWeatherObjectAndSync(so);
        if (held < 1 || stage != Weather2Sky.FUNNEL_STAGE + 3) h.fail("The F4 funnel was not held back a stage (stage " + stage + ")");
        else if (max != Weather2Sky.FUNNEL_STAGE) h.fail("The funnel may still grow to stage " + max + " in the Wake");
        else h.succeed();
    }

    /**
     * Vanilla's precipitation tick fills a cauldron under a summoned WS&amp;T storm, and not under a clear sky (#510).
     * Its own batch: the storm it summons would otherwise rain on the tests beside it.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_weather2_rain")
    public static void aCauldronFillsUnderAStormNotUnderAClearSky(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(0, 1, 0), at = h.absolutePos(rel);
        for (int y = 2; y < 10; y++) h.setBlock(new BlockPos(0, y, 0), Blocks.AIR);
        h.setBlock(rel, Blocks.CAULDRON);
        Sky.clearStorms(level, at);
        boolean clear = !Sky.precipitating(level, at);
        for (int i = 0; i < 200; i++) level.tickPrecipitation(at);
        boolean filledClear = !level.getBlockState(at).is(Blocks.CAULDRON);
        Sky.summonThunder(level, at);
        boolean wet = Sky.precipitating(level, at);
        for (int i = 0; i < 200; i++) level.tickPrecipitation(at);
        boolean filledStorm = level.getBlockState(at).is(Blocks.WATER_CAULDRON);
        Sky.clearStorms(level, at);
        if (!clear) h.fail("Clearing the storms left rain over the cauldron");
        else if (filledClear) h.fail("A cauldron under a clear sky filled: " + level.getBlockState(at));
        else if (!wet) h.fail("The summoned storm isn't raining over the cauldron");
        else if (!filledStorm) h.fail("A cauldron under the storm stayed " + level.getBlockState(at));
        else h.succeed();
    }
}
