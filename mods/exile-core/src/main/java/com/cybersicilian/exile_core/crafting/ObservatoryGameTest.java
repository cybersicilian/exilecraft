package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The observatory, the Arcana bench's tier 4 (#2904): it wants the open sky over the bench (a glass roof lets it
 * through, a stone one doesn't), and its night and moon workings ({@link SkyWorkings}) come off only under their sky.
 * The night half runs the clock to the bench's own midnight and puts it back; where no night comes (a polar summer)
 * it checks only that the day refuses.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ObservatoryGameTest {
    private ObservatoryGameTest() {}

    private static final BlockPos BENCH = new BlockPos(2, 1, 2);

    private static StationLadder arcana() {
        return StationLadders.INSTANCE.family("arcana").orElseThrow(() -> new IllegalStateException("no arcana ladder"));
    }

    private static Set<String> kinds(GameTestHelper h) {
        return StationTiers.kinds(h.getLevel(), h.absolutePos(BENCH), arcana());
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tierFourWantsTheOpenSky(GameTestHelper h) {
        h.assertTrue(arcana().tier(arcana().top()).parts().contains(StationTiers.OPEN_SKY),
                "the arcana ladder's top tier names the open sky: " + arcana().tier(arcana().top()).parts());
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        h.setBlock(BENCH.above(2), Blocks.GLASS);   // a skylight: the telescope sees through it
        h.succeedWhen(() -> h.assertTrue(kinds(h).contains(StationTiers.OPEN_SKY), "glass over the bench keeps the sky open"));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aStoneRoofShutsTheSky(GameTestHelper h) {
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        h.setBlock(BENCH.above(2), Blocks.STONE);
        h.succeedWhen(() -> h.assertTrue(!kinds(h).contains(StationTiers.OPEN_SKY), "stone over the bench shuts the sky"));
    }

    @GameTest(template = "empty")
    public static void nightWorkingsWaitForTheirSky(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BENCH);
        h.assertTrue(SkyWorkings.INSTANCE.rule(ResourceLocation.parse("ars_nouveau:archmage_book_upgrade")) != null,
                "the archmage book is a night working");
        SkyWorkings.Rule night = new SkyWorkings.Rule(true, Set.of());
        long was = level.getDayTime();
        try {
            if (LocalSky.bringNight(level, at)) {
                // Off the globe (Core alone publishes no frame) night is vanilla's isDay(), which reads the sky
                // darkness the level works out once at the top of its tick: work it out again for the new clock.
                level.updateSkyBrightness();
                h.assertTrue(LocalSky.nightAt(level, at), "the clock ran on to the bench's night");
                h.assertTrue(night.holds(level, at), "a night working comes off at night");
                int phase = level.getMoonPhase();
                h.assertTrue(new SkyWorkings.Rule(false, Set.of(phase)).holds(level, at), "under its own moon");
                h.assertTrue(!new SkyWorkings.Rule(false, Set.of((phase + 4) % 8)).holds(level, at), "not under another moon");
                level.setDayTime(level.getDayTime() + 12000);   // half a day on: the bench's noon
                level.updateSkyBrightness();
            }
            if (!LocalSky.nightAt(level, at)) {
                h.assertTrue(!night.holds(level, at), "a night working is refused by day");
                h.assertTrue(!new SkyWorkings.Rule(false, Set.of(level.getMoonPhase())).holds(level, at),
                        "a moon working is a night working too");
            }
        } finally {
            level.setDayTime(was);
            level.updateSkyBrightness();
        }
        h.succeed();
    }
}
