package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.ProvocationRules.Outcome;
import com.cybersicilian.exile.rules.ProvocationRules.Row;
import com.cybersicilian.exile.rules.ProvocationRules.Step;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTests for {@link Provocations} (#3375). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProvocationGameTest {
    private ProvocationGameTest() {}

    @GameTest(template = "empty")
    public static void fellingHuntingAndDrillingWarnThenSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        for (String id : new String[]{"felling", "over_hunting", "deep_drilling"}) {
            Row row = Provocations.INSTANCE.row(id);
            helper.assertTrue(row != null, "provocation row " + id + " loads");
            Provocations.reset(level, pos, id);
            Step pre = Provocations.record(level, pos, id, row.warnAt() - 1, Math.max(1, row.minAct()), null);
            helper.assertTrue(pre.outcome() == Outcome.QUIET, id + " below warnAt is quiet");
            Step warn = Provocations.record(level, pos, id, 1, Math.max(1, row.minAct()), null);
            helper.assertTrue(warn.outcome() == Outcome.WARN, id + " crossing warnAt warns");
            Step spawn = Provocations.record(level, pos, id, row.spawnAt() - row.warnAt(), Math.max(1, row.minAct()), null);
            helper.assertTrue(spawn.outcome() == Outcome.SPAWN, id + " crossing spawnAt spawns");
        }
        helper.succeed();
    }
}
