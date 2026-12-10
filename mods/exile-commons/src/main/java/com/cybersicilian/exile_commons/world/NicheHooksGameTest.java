package com.cybersicilian.exile_commons.world;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Niche skills Exile Commons trains (#3017): overhearing two townsfolk pays Gossip, and a raid seen from the watch as it
 * musters pays Watchkeeping. The raid's watcher stands in by predicate: the empty template has no town and no night.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NicheHooksGameTest {
    private NicheHooksGameTest() {}

    @GameTest(template = "empty")
    public static void overhearingTwoTownsfolkTrainsGossip(GameTestHelper helper) {
        gains(helper, "nk_overhear", Skill.require("gossip"), 1, p -> {
            for (int dx : new int[] {2, 3}) {
                TownspersonEntity t = CommonsRegistries.TOWNSPERSON.get().spawn(helper.getLevel(), p.blockPosition().offset(dx, 0, 0),
                        MobSpawnType.COMMAND);
                if (t != null) t.setNoAi(true);
            }
            if (!Overhearing.overhear(p)) helper.fail("two townsfolk side by side were not overheard");
        });
    }

    @GameTest(template = "empty")
    public static void aRaidSeenFromTheWatchTrainsWatchkeeping(GameTestHelper helper) {
        gains(helper, "nk_spot_raid", Skill.require("watchkeeping"), 1, p -> {
            if (NightWatch.raidSeen(helper.getLevel(), p.blockPosition().offset(40, 0, 0), w -> w == p) < 1) {
                helper.fail("the watcher did not see the raid muster");
            }
        });
    }
}
