package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1020: bosses keep health above vanilla's 1024 ceiling. The Slag Regent spawns at its own 5400, and a Gale Orrery
 * scaled for four players reaches 5200 x 3.25 = 16900 with its share of health kept. Both spawn once every chunk round
 * them ticks entities ({@link Arena#whenLoaded}, #2090): the 1-block template forces only its own chunk.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HealthCeilingGameTest {
    private HealthCeilingGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "health_ceiling")
    public static void regentAndScaledOrreryPassVanillaCeiling(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-7, 0, -7), new BlockPos(13, 0, 13), () -> spawnAndCheck(helper));
    }

    private static void spawnAndCheck(GameTestHelper helper) {
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
        GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 2, 3));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(regent.getMaxHealth() == 5400F, "the Regent's max health is " + regent.getMaxHealth());
            helper.assertTrue(regent.getHealth() == 5400F, "the Regent spawned with " + regent.getHealth());

            PartyScaling.scale(orrery, Scaling.partyHealthFactor(4, PlayerData.CFG));
            float expected = (float) (5200 * Scaling.partyHealthFactor(4, PlayerData.CFG));
            helper.assertTrue(orrery.getMaxHealth() > Scaling.VANILLA_MAX_HEALTH,
                    "the four-player Orrery is clamped at " + orrery.getMaxHealth());
            helper.assertTrue(Math.abs(orrery.getMaxHealth() - expected) < 1.0E-3F,
                    "the four-player Orrery has " + orrery.getMaxHealth() + ", expected " + expected);
            helper.assertTrue(orrery.getHealth() == orrery.getMaxHealth(), "scaling lost the Orrery's share of health");

            regent.discard();
            orrery.discard();
            helper.succeed();
        });
    }
}
