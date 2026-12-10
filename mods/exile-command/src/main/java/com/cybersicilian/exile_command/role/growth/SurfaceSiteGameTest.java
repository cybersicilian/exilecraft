package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Surface sites (#2752), on a test's own ground (no generated world): a steading, a hamlet and a hub each stand where
 * they meet one, two and three needs; water is a stream, river, lake or shore near; a crossing is a stream to ford, a
 * river narrow enough to bridge, or a pass between heights; a wide river or a plain is no crossing, and a spot in the
 * water is never taken.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SurfaceSiteGameTest {
    private SurfaceSiteGameTest() {
    }

    static final int GROUND = 64;

    static SurfaceSite.Land plain() {
        return (x, z) -> new SurfaceSite.Column(GROUND, SurfaceSite.Water.NONE);
    }

    /** Plain ground with a band of water of one kind from x {@code from} to {@code to}. */
    static SurfaceSite.Land band(SurfaceSite.Water water, int from, int to) {
        return (x, z) -> new SurfaceSite.Column(GROUND, x >= from && x <= to ? water : SurfaceSite.Water.NONE);
    }

    /** A dry valley running east and west: level along it, ground 12 higher past 12 blocks north and south. */
    static SurfaceSite.Land valley() {
        return (x, z) -> new SurfaceSite.Column(Math.abs(z) >= 12 ? GROUND + 12 : GROUND, SurfaceSite.Water.NONE);
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aPlainMeetsNoNeedUnlessARuinShelters(GameTestHelper h) {
        SiteScore.Score bare = SurfaceSite.score(plain(), 0, 0, false);
        h.assertFalse(bare.water() || bare.crossing(), "a dry plain met a need");
        h.assertTrue(SurfaceSite.choose(plain(), 0, 0, Settlements.Size.STEADING, false).isEmpty(), "a steading was sited with no need met");
        Optional<SiteScore.Pick> steading = SurfaceSite.choose(plain(), 0, 0, Settlements.Size.STEADING, true);
        h.assertTrue(steading.isPresent() && steading.get().floor() == GROUND + 1 && steading.get().x() == 0,
                "a ruin near should shelter a steading on the middle spot, standing on the ground");
        h.assertTrue(SurfaceSite.choose(plain(), 0, 0, Settlements.Size.HAMLET, true).isPresent(), "a ruin alone should site a hamlet (#3091)");
        h.assertTrue(SurfaceSite.choose(plain(), 0, 0, Settlements.Size.HUB, true).isEmpty(), "a hub needs two needs met");
        h.assertTrue(SurfaceSite.choose((x, z) -> new SurfaceSite.Column(GROUND + 20, SurfaceSite.Water.NONE), 0, 0,
                Settlements.Size.STEADING, false).isEmpty(), "a high plain is no pass");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aStreamIsWaterAndAFordSoAHamletAndWithARuinAHub(GameTestHelper h) {
        SurfaceSite.Land stream = band(SurfaceSite.Water.STREAM, 8, 12);
        SiteScore.Score s = SurfaceSite.score(stream, 0, 0, false);
        h.assertTrue(s.water() && s.crossing(), "a stream beside the spot should be water and a ford");
        h.assertTrue(s.enough(Settlements.Size.HAMLET), "water and a crossing should site a hamlet");
        h.assertTrue(s.enough(Settlements.Size.HUB), "water and a crossing should site a hub, a ruin or not (#3091)");
        h.assertTrue(SurfaceSite.choose(stream, 0, 0, Settlements.Size.HUB, false).isPresent(), "a stream and its ford should site a hub");
        h.assertTrue(SiteScore.needsFor(Settlements.Size.HUB, SiteHistory.Mark.LIVING) == Settlements.Size.HAMLET,
                "a seat of history should need a size less");
        h.assertTrue(SurfaceSite.choose(plain(), 0, 0, SiteScore.needsFor(Settlements.Size.HUB, SiteHistory.Mark.LIVING), true).isPresent(),
                "a ruin on a living seat should site a hub");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aRiverIsACrossingOnlyWhereItNarrows(GameTestHelper h) {
        SiteScore.Score narrows = SurfaceSite.score(band(SurfaceSite.Water.RIVER, 15, 25), 0, 0, false);
        h.assertTrue(narrows.water() && narrows.crossing(), "a river with its far bank in reach should be a crossing");
        SiteScore.Score wide = SurfaceSite.score(band(SurfaceSite.Water.RIVER, 15, 200), 0, 0, false);
        h.assertTrue(wide.water() && !wide.crossing(), "a river too wide to span was read as a crossing");
        SiteScore.Score lake = SurfaceSite.score(band(SurfaceSite.Water.LAKE, 15, 25), 0, 0, false);
        h.assertTrue(lake.water() && !lake.crossing(), "a lake shore is water, not a crossing");
        SiteScore.Score coast = SurfaceSite.score(band(SurfaceSite.Water.SHORE, 15, 200), 0, 0, false);
        h.assertTrue(coast.water(), "a shore near should count as water (the coast)");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aValleyBetweenHeightsIsAPass(GameTestHelper h) {
        SiteScore.Score s = SurfaceSite.score(valley(), 0, 0, false);
        h.assertTrue(s.crossing() && !s.water(), "a dry valley between heights should be a pass and nothing else");
        h.assertTrue(SurfaceSite.choose(valley(), 0, 0, Settlements.Size.STEADING, false).isPresent(), "a pass alone should site a steading");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aSpotInTheWaterIsPassedOverForTheBankBeside(GameTestHelper h) {
        // Water over the middle spot and the north and south ones: the spots 32 blocks east and west are dry, with the
        // water's edge on their ring (12 blocks out from the middle).
        SurfaceSite.Land stream = band(SurfaceSite.Water.STREAM, -14, 14);
        Optional<SiteScore.Pick> p = SurfaceSite.choose(stream, 0, 0, Settlements.Size.HAMLET, false);
        h.assertTrue(p.isPresent() && p.get().x() != 0, "the hamlet should stand on the bank, not in the stream");
        h.assertTrue(SurfaceSite.choose(band(SurfaceSite.Water.SEA, -1000, 1000), 0, 0, Settlements.Size.STEADING, true).isEmpty(),
                "a settlement was sited in the sea");
        h.succeed();
    }
}
