package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1961's done-when, as far as a test world goes: the Vigil's dead never answer a blow, a struck revenant rises where
 * it fell, and after the shot none is left and none rises. The dead are stationed in the test's own space; the roll's
 * filling of the real Vigil is not exercised here. The test puts the world flag back as it found it, and runs in its
 * own batch because it clears and sets that flag.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VigilGameTest {
    private VigilGameTest() {
    }

    @GameTest(template = "empty", batch = "vigil", timeoutTicks = 3 * VigilDead.RISE_AFTER)
    public static void theDeadIgnoreBlowsRiseAndGoUpWithTheShot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FoundryData flags = FoundryData.get(level.getServer());
        boolean wasFired = flags.hasFlag(CannonShot.FLAG);
        flags.clearFlag(CannonShot.FLAG);
        Runnable restore = () -> {
            if (wasFired) flags.setFlag(CannonShot.FLAG);
            else flags.clearFlag(CannonShot.FLAG);
        };
        // The runner's barrier cage roofs the template at y 2, where the acolyte's pew is: it did not fit there
        // (station refuses a place the dead would collide in). Open the cage first.
        Arena.open(helper, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        BlockPos pew = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pew.below(), Blocks.TUFF_BRICKS.defaultBlockState());
        level.setBlockAndUpdate(post.below(), Blocks.TUFF_BRICKS.defaultBlockState());
        AABB space = new AABB(post).inflate(8.0);

        AcolyteEntity acolyte = VigilDead.ACOLYTE.get().create(level);
        RevenantEntity revenant = VigilDead.REVENANT.get().create(level);
        if (acolyte == null || revenant == null || !VigilDead.station(level, acolyte, pew, -1)
                || !VigilDead.station(level, revenant, post, -1)) {
            restore.run();
            helper.fail("the Vigil's dead could not be stationed");
            return;
        }
        revenant.keep(post, post.above(2));

        acolyte.hurt(level.damageSources().generic(), 4.0F);
        if (!acolyte.isAlive() || acolyte.getTarget() != null) {
            restore.run();
            helper.fail("a struck acolyte died of a tap or turned on someone");
            return;
        }

        revenant.kill();
        helper.runAfterDelay(VigilDead.RISE_AFTER + 5, () -> {
            try {
                helper.assertTrue(level.getEntitiesOfClass(RevenantEntity.class, space, LivingEntity::isAlive).size() == 1,
                        "the struck revenant did not rise where it fell");

                flags.setFlag(CannonShot.FLAG);
                VigilDead.shot(level, post);
                helper.assertTrue(level.getEntitiesOfClass(VigilDeadEntity.class, space, LivingEntity::isAlive).isEmpty(),
                        "the shot left some of the dead standing");
            } catch (RuntimeException e) {
                restore.run();
                throw e;
            }
            RevenantEntity late = VigilDead.REVENANT.get().create(level);
            if (late == null || !VigilDead.station(level, late, post, -1)) {
                restore.run();
                helper.fail("a revenant could not be stationed after the shot");
                return;
            }
            late.kill();
            helper.runAfterDelay(VigilDead.RISE_AFTER + 5, () -> {
                try {
                    helper.assertTrue(level.getEntitiesOfClass(RevenantEntity.class, space, LivingEntity::isAlive).isEmpty(),
                            "a revenant rose after the shot");
                } finally {
                    restore.run();
                }
                helper.succeed();
            });
        });
    }
}
