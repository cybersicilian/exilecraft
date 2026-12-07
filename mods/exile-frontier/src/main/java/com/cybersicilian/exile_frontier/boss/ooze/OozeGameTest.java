package com.cybersicilian.exile_frontier.boss.ooze;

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
 * The Ooze Regent's Drink, headless (docs/bosses/02-ooze-regent.md § The memorable moment): at half health it goes
 * under the island, where nothing reaches it, and comes back up in phase two with its cycle started over.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OozeGameTest {
    private OozeGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ooze_drink")
    public static void halfHealthDrinksItUnder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        Vec3 at = Vec3.atBottomCenterOf(floor);
        AABB around = new AABB(at, at).inflate(24.0);
        OozeRegentEntity made = FrontierRegistries.OOZE_REGENT.get().create(level);
        helper.assertTrue(made != null, "no Ooze Regent made");
        made.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        made.setCentre(floor);
        level.addFreshEntity(made);
        TestEnd.then(helper, () -> level.getEntitiesOfClass(OozeRegentEntity.class, around).forEach(Entity::discard));
        java.util.function.Supplier<OozeRegentEntity> regent = () -> {
            List<OozeRegentEntity> all = level.getEntitiesOfClass(OozeRegentEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Ooze Regent, found " + all.size());
            return all.get(0);
        };
        helper.startSequence()
                .thenExecute(() -> {
                    regent.get().wakeForTest();
                    regent.get().setHealth(regent.get().getMaxHealth() * 0.49F);
                })
                .thenWaitUntil(() -> helper.assertTrue(regent.get().drinking(), "half health never started the Drink"))
                .thenWaitUntil(() -> helper.assertTrue(regent.get().beneath(), "it never went under"))
                .thenExecute(() -> helper.assertTrue(regent.get().isInvulnerableTo(regent.get().damageSources().generic()),
                        "under the island, it can be hurt"))
                .thenWaitUntil(() -> helper.assertFalse(regent.get().drinking(), "it never came back up"))
                .thenExecute(() -> {
                    helper.assertFalse(regent.get().beneath(), "it came up still hidden");
                    helper.assertTrue(regent.get().phase() == 2, "it came up in phase " + regent.get().phase());
                })
                .thenSucceed();
    }
}
