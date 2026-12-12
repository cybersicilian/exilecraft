package com.cybersicilian.exile_frontier.starwake;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.dissonance.Harmonizers;
import com.cybersicilian.exile_frontier.dissonance.SourGround;
import com.cybersicilian.exile_frontier.dissonance.SourSpread;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Starwake (#2288): alien matter beats the Dissonance on contact, stops under {@link StarwakeGround#SPREAD},
 * obeys wards and Harmonizer steering, and seeds from a Second Starfall crater.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StarwakeSpreadGameTest {
    private StarwakeSpreadGameTest() {
    }

    @GameTest(template = "empty")
    public static void starwakeOverwritesDissonanceOnContact(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos crust = new BlockPos(1, 2, 1);
        BlockPos sourTurf = new BlockPos(2, 2, 1);
        BlockPos sourSoil = new BlockPos(2, 2, 2);
        BlockPos sourStone = new BlockPos(2, 2, 3);

        h.setBlock(crust, StarwakeGround.STARWAKE_CRUST.get());
        h.setBlock(sourTurf, SourGround.SOUR_TURF.get());
        h.setBlock(sourSoil, SourGround.SOUR_SOIL.get());
        h.setBlock(sourStone, SourGround.SOUR_STONE.get());

        // Starwake beats Dissonance across all three ground kinds.
        h.assertTrue(StarwakeSpread.wake(level, h.absolutePos(sourTurf)), "Starwake should overwrite sour turf");
        h.assertTrue(h.getBlockState(sourTurf).is(StarwakeGround.STARWAKE_CRUST.get()),
                "sour turf should turn into starwake crust");
        h.assertTrue(StarwakeSpread.wake(level, h.absolutePos(sourSoil)), "Starwake should overwrite sour soil");
        h.assertTrue(h.getBlockState(sourSoil).is(StarwakeGround.STARWAKE_LOAM.get()),
                "sour soil should turn into starwake loam");
        h.assertTrue(StarwakeSpread.wake(level, h.absolutePos(sourStone)), "Starwake should overwrite sour stone");
        h.assertTrue(h.getBlockState(sourStone).is(StarwakeGround.STARWAKE_SLATE.get()),
                "sour stone should turn into starwake slate");

        // Dissonance can never overwrite Starwake back.
        h.assertFalse(SourSpread.sour(level, h.absolutePos(crust)), "Dissonance must not overwrite Starwake crust");
        h.assertFalse(SourSpread.sour(level, h.absolutePos(sourStone)), "Dissonance must not overwrite Starwake slate");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void starwakeObeysGameRuleWardsAndHarmonizer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var rule = level.getGameRules().getRule(StarwakeGround.SPREAD);
        int saved = rule.get();
        try {
            // Game rule 0 stops spread completely.
            rule.set(0, level.getServer());
            BlockPos origin = new BlockPos(1, 2, 1);
            BlockPos target = new BlockPos(2, 2, 1);
            h.setBlock(origin, StarwakeGround.STARWAKE_CRUST.get());
            h.setBlock(target, Blocks.GRASS_BLOCK);
            h.assertTrue(StarwakeSpread.effectiveChance(level) == 0, "effectiveChance should be 0 when game rule is 0");
            h.assertFalse(StarwakeSpread.from(level, h.absolutePos(origin), level.random),
                    "Starwake must not spread when exileStarwakeSpread is 0");

            // Bellbronze edging holds back the front.
            rule.set(100, level.getServer());
            BlockPos warded = new BlockPos(4, 2, 1);
            h.setBlock(warded, Blocks.GRASS_BLOCK);
            h.setBlock(new BlockPos(5, 2, 1), SourGround.BELLBRONZE_EDGING.get());
            h.assertFalse(StarwakeSpread.wake(level, h.absolutePos(warded)),
                    "Bellbronze edging must hold back Starwake spread");

            // Harmonizer tunes Starwake back to healthy ground.
            BlockPos loam = new BlockPos(1, 2, 3);
            BlockPos slate = new BlockPos(2, 2, 3);
            h.setBlock(loam, StarwakeGround.STARWAKE_LOAM.get());
            h.setBlock(slate, StarwakeGround.STARWAKE_SLATE.get());
            h.assertTrue(Harmonizers.tune(level, h.absolutePos(origin)), "Harmonizer should tune starwake crust");
            h.assertTrue(h.getBlockState(origin).is(Blocks.GRASS_BLOCK), "starwake crust should tune back to grass");
            h.assertTrue(Harmonizers.tune(level, h.absolutePos(loam)), "Harmonizer should tune starwake loam");
            h.assertTrue(h.getBlockState(loam).is(Blocks.DIRT), "starwake loam should tune back to dirt");
            h.assertTrue(Harmonizers.tune(level, h.absolutePos(slate)), "Harmonizer should tune starwake slate");
            h.assertTrue(h.getBlockState(slate).is(Blocks.STONE), "starwake slate should tune back to stone");
        } finally {
            rule.set(saved, level.getServer());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void craterSeedsStarwakeMatter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int dx = 0; dx < 5; dx++) {
            for (int dz = 0; dz < 5; dz++) {
                h.setBlock(new BlockPos(dx, 2, dz), dx == 2 && dz == 2 ? SourGround.SOUR_TURF.get() : Blocks.GRASS_BLOCK);
            }
        }
        int seeded = StarwakeCrater.seed(level, h.absolutePos(new BlockPos(2, 2, 2)), 2);
        h.assertTrue(seeded > 0, "StarwakeCrater.seed should convert exposed ground into Starwake matter");
        h.assertTrue(h.getBlockState(new BlockPos(2, 2, 2)).is(StarwakeGround.STARWAKE_SLATE.get()),
                "Crater centre should turn to Starwake Slate even over Sour Turf");
        h.succeed();
    }
}
