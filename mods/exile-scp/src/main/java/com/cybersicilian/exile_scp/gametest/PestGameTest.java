package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.mutation.Mutation;
import com.cybersicilian.exile_scp.mutation.Mutations;
import com.cybersicilian.exile_scp.pest.PestEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** EX-003 Pest (#1056): the swarm (one takes prey, the pack takes it) and the volatile form's burst. */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PestGameTest {
    private PestGameTest() {}

    private static void floor(GameTestHelper h) {
        CarbuncleGameTest.clear(h, 12);
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** The swarm reaches across neighbouring test cells, so each swarm test runs in a batch of its own. */
    @GameTest(template = "specimen_cell", batch = "pest_swarm_pack")
    public static void hurtingOnePestTurnsThePack(GameTestHelper h) {
        floor(h);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 1, 2.5));
        zombie.setNoAi(true);
        List<PestEntity> pack = List.of(
                h.spawn(ScpRegistry.PEST.get(), new Vec3(0.5, 1, 0.5)),
                h.spawn(ScpRegistry.PEST.get(), new Vec3(1.5, 1, 0.5)),
                h.spawn(ScpRegistry.PEST.get(), new Vec3(2.5, 1, 0.5)));
        // Hurt it once it has lived a tick or two: HurtByTargetGoal ignores a hurt stamped at tickCount 0.
        h.startSequence()
                .thenExecuteAfter(2, () -> pack.get(0).hurt(h.getLevel().damageSources().mobAttack(zombie), 1.0F))
                .thenWaitUntil(() -> {
                    for (PestEntity p : pack) {
                        if (p.getTarget() != zombie) h.fail("every pest should turn on the zombie that hurt one; pest "
                                + pack.indexOf(p) + " targets " + p.getTarget() + ", was hurt by " + p.getLastHurtByMob());
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "specimen_cell", batch = "pest_swarm_range")
    public static void rallyDoesNotRelayBeyondItsRange(GameTestHelper h) {
        floor(h);
        Zombie prey = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 1, 2.5));
        prey.setNoAi(true);
        PestEntity caller = h.spawn(ScpRegistry.PEST.get(), new Vec3(0.5, 1, 0.5));
        PestEntity neighbor = h.spawn(ScpRegistry.PEST.get(), new Vec3(10.5, 1, 0.5));
        PestEntity distant = h.spawn(ScpRegistry.PEST.get(), new Vec3(20.5, 1, 0.5));
        caller.setTarget(prey);
        String fault = neighbor.getTarget() != prey ? "a nearby pest should join the swarm"
                : distant.getTarget() != null ? "the rally should not relay beyond the caller's range" : null;
        // The two far pests stand outside the cell, where the test's cleanup does not reach.
        neighbor.discard();
        distant.discard();
        if (fault != null) h.fail(fault);
        else h.succeed();
    }

    @GameTest(template = "specimen_cell")
    public static void aVolatilePestBurstsWithoutBreakingBlocks(GameTestHelper h) {
        floor(h);
        Mutation volatileForm = Mutations.get("exile_scp:volatile");
        if (volatileForm == null) {
            h.fail("the volatile mutation (data/exile_scp/exile/mutations/volatile.json) did not load");
            return;
        }
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 1, 2.5));
        zombie.setNoAi(true);
        float before = zombie.getHealth();
        PestEntity pest = h.spawn(ScpRegistry.PEST.get(), new Vec3(1.5, 1, 1.5));
        pest.setNoAi(true);
        pest.setMutation(volatileForm);
        pest.kill();
        h.runAfterDelay(2, () -> {
            if (zombie.getHealth() >= before) h.fail("the burst should hurt the zombie beside the pest");
            else if (!h.getBlockState(new BlockPos(1, 0, 1)).is(Blocks.STONE)) h.fail("the burst should break no block");
            else h.succeed();
        });
    }
}
