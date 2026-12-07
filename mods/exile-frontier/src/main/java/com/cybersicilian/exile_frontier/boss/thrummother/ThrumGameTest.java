package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Thrummother's verb, headless (docs/bosses/04-thrummother.md § GameTests, 1): a dance along spoke b with n
 * buzzes lands its circle on spoke b, {@code 4n - 2} blocks out, exactly {@code 42 + 8n} ticks after its turn.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThrumGameTest {
    private ThrumGameTest() {
    }

    private static final int SPOKE = 4, BUZZES = 3;

    @GameTest(template = "empty", timeoutTicks = 200, batch = "thrummother_dance")
    public static void danceLandsWhereItSays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        Vec3 c = Vec3.atBottomCenterOf(floor);
        AABB around = new AABB(c, c).inflate(24.0);
        ThrummotherEntity made = FrontierRegistries.THRUMMOTHER.get().create(level);
        helper.assertTrue(made != null, "no Thrummother made");
        made.moveTo(c.x, c.y, c.z, 0.0F, 0.0F);
        made.setCentre(floor);
        level.addFreshEntity(made);
        TestEnd.then(helper, () -> level.getEntitiesOfClass(ThrummotherEntity.class, around).forEach(Entity::discard));
        java.util.function.Supplier<ThrummotherEntity> queen = () -> {
            List<ThrummotherEntity> all = level.getEntitiesOfClass(ThrummotherEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Thrummother, found " + all.size());
            return all.get(0);
        };
        helper.startSequence()
                .thenExecute(() -> {
                    queen.get().wakeForTest();
                    queen.get().dance().start(level, SPOKE, BUZZES);
                })
                .thenWaitUntil(() -> helper.assertTrue(queen.get().dance().tookTicks() >= 0, "the swarm never landed"))
                .thenExecute(() -> {
                    ThrumDance dance = queen.get().dance();
                    long want = 42 + 8L * BUZZES;
                    helper.assertTrue(dance.tookTicks() == want, "it landed " + dance.tookTicks() + " ticks after the turn, not " + want);
                    Vec3 at = dance.landedAt();
                    helper.assertTrue(ThrumDance.spokeOf(c, at) == SPOKE, "it landed on spoke " + ThrumDance.spokeOf(c, at));
                    double out = Math.hypot(at.x - c.x, at.z - c.z);
                    helper.assertTrue(Math.abs(out - (4.0 * BUZZES - 2.0)) < 0.01, "it landed " + out + " blocks out");
                })
                .thenSucceed();
    }
}
