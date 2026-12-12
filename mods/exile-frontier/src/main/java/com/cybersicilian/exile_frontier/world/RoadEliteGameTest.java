package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile.rules.RoadElites;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTests for Via Romana night road elites and their road bounty (#3378). */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoadEliteGameTest {
    private RoadEliteGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nightRoadEliteSpawnsOncePerRegionAndPaysBounty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RoadElitePatrols.resetForTest(level);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));

        helper.assertTrue(RoadElitePatrols.trySpawnAt(level, pos, 3, false, true).isEmpty(), "no road elite by day");
        helper.assertTrue(RoadElitePatrols.trySpawnAt(level, pos, 1, true, true).isEmpty(), "no road elite below Act 2");
        helper.assertTrue(RoadElitePatrols.trySpawnAt(level, pos, 3, true, false).isEmpty(), "no road elite off road");

        Optional<Mob> eliteOpt = RoadElitePatrols.trySpawnAt(level, pos, 3, true, true);
        helper.assertTrue(eliteOpt.isPresent(), "one night road elite places on the road in Act 3");
        Mob elite = eliteOpt.get();
        helper.assertTrue(elite.getPersistentData().getInt(MobLevels.TAG) == RoadElites.levelForAct(3),
                "elite carries Act 3 regional level");
        helper.assertTrue(RoadElitePatrols.trySpawnAt(level, pos, 3, true, true).isEmpty(),
                "a second road elite cannot place in the same region the same night");

        ServerPlayer hunter = MockPlayers.join(helper, "road_hunter");
        try {
            long before = Purse.balance(hunter);
            elite.hurt(level.damageSources().playerAttack(hunter), elite.getMaxHealth() * 10.0F);
            long gained = Purse.balance(hunter) - before;
            helper.assertTrue(gained == RoadElites.bountyForAct(3),
                    "killing the road elite pays the Act 3 road bounty, got " + gained);
        } finally {
            MockPlayers.leave(hunter);
            if (elite.isAlive()) elite.discard();
        }
        helper.succeed();
    }
}
