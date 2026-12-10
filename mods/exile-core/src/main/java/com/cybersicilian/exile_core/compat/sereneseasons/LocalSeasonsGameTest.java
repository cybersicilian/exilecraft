package com.cybersicilian.exile_core.compat.sereneseasons;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.geo.GeoFrames;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import sereneseasons.init.ModFertility;
import sereneseasons.season.SeasonHandler;
import sereneseasons.season.SeasonHooks;
import sereneseasons.season.SeasonTime;

/**
 * Local seasons against the real Serene Seasons (#1786; run with {@code -PwithSereneSeasons}): at mirrored latitudes
 * the temperature and wheat's fertility are opposite seasons'; the equator has neither; off the globe one season
 * holds everywhere. Registered by {@code ExileCompat} only when Serene Seasons is loaded.
 */
@PrefixGameTestTemplate(false)
public final class LocalSeasonsGameTest {
    private static final double POLE = 8000;
    /** 45° N, the equator and 45° S on a frame whose south pole lies {@link #POLE} out; under the height where temperature varies by place. */
    private static final BlockPos NORTH = new BlockPos(2000, 64, 0), EQUATOR = new BlockPos(4000, 64, 0), SOUTH = new BlockPos(6000, 64, 0);
    private static final int MIDSUMMER = 4, MIDWINTER = 10;

    private LocalSeasonsGameTest() {
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_seasons", timeoutTicks = 200)
    public static void theSouthHasTheOppositeSeason(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var saved = SeasonHandler.getSeasonSavedData(level);
        int was = saved.seasonCycleTicks;
        try {
            GeoFrames.publish(level.getServer(), Map.of(Level.OVERWORLD.location(), new Geo.Frame(POLE, 63)));
            saved.seasonCycleTicks = month(MIDSUMMER);
            float warm = temperature(level, NORTH), cold = temperature(level, SOUTH), equator = temperature(level, EQUATOR);
            h.assertTrue(warm - cold > 0.5F, "In Highsun 45 N should be far warmer than 45 S: " + warm + " and " + cold);
            h.assertTrue(equator == warm, "The equator is always midsummer: " + equator);
            h.assertTrue(fertile(level, NORTH) && !fertile(level, SOUTH) && fertile(level, EQUATOR), "Wheat grows in the north's summer only");
            saved.seasonCycleTicks = month(MIDWINTER);
            h.assertTrue(temperature(level, NORTH) == cold && temperature(level, SOUTH) == warm, "In Longnight the temperatures trade places");
            h.assertTrue(temperature(level, EQUATOR) == equator, "The equator's temperature doesn't turn");
            h.assertTrue(!fertile(level, NORTH) && fertile(level, SOUTH) && fertile(level, EQUATOR), "Wheat grows in the south's summer");
            GeoFrames.publish(level.getServer(), Map.of());
            h.assertTrue(temperature(level, NORTH) == cold && temperature(level, SOUTH) == cold, "Off the globe one season holds everywhere");
            h.assertTrue(!fertile(level, SOUTH), "Off the globe winter is winter");
        } finally {
            saved.seasonCycleTicks = was;
            GeoFrames.publish(level.getServer(), Map.of());
        }
        h.succeed();
    }

    private static int month(int month) {
        return month * SeasonTime.ZERO.getSubSeasonDuration() + SeasonTime.ZERO.getSubSeasonDuration() / 2;
    }

    private static float temperature(ServerLevel level, BlockPos pos) {
        return SeasonHooks.getBiomeTemperature(level, level.getBiome(pos), pos);
    }

    private static boolean fertile(ServerLevel level, BlockPos pos) {
        return ModFertility.isCropFertile("minecraft:wheat", level, pos);
    }
}
