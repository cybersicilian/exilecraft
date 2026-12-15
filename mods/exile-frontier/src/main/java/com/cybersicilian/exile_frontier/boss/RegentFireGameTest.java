package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Slag Regent's glob fire is a block the fight laid ({@link FightBlocks.Laid}), saved with the Regent, so it still
 * goes out on time after the Regent is unloaded and read back (#1018). The fire stands on netherrack, which never lets
 * fire burn out by itself, so only the Regent can put it out.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegentFireGameTest {
    private RegentFireGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = SlagRegentEntity.GLOB_FIRE_TICKS + 200, batch = "regent_fire_reload")
    public static void globFireGoesOutAfterAReload(GameTestHelper helper) {
        for (int x = -2; x <= 6; x++) {
            for (int z = -2; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        BlockPos fire = new BlockPos(5, 2, 5);
        helper.setBlock(fire.below(), Blocks.NETHERRACK);
        helper.setBlock(fire, Blocks.FIRE);
        BlockPos at = helper.absolutePos(fire);
        ServerLevel level = helper.getLevel();
        // The runner keeps only the template's own chunk ticking; the Regent stands a block east and south of it and
        // the fire five, so on a plot near a chunk's east or south edge either is in a chunk that never ticks ("the
        // Regent has not ticked", 2026-12-15). The chunks round them are held for the test.
        ChunkHold.around(level, new ChunkPos(helper.absolutePos(new BlockPos(1, 2, 1))), 1).untilEnd(helper);
        SlagRegentEntity first = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
        Entity[] reloaded = new Entity[1];
        TestEnd.then(helper, () -> {
            first.discard();
            if (reloaded[0] != null) reloaded[0].discard();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(first.tickCount > 0, "the Regent has not ticked: at "
                        + first.position() + ", removed " + first.isRemoved() + ", his chunk ticks entities "
                        + level.isPositionEntityTicking(first.blockPosition()) + ", the test stands at "
                        + helper.absolutePos(BlockPos.ZERO)))
                .thenExecute(() -> {
                    first.rememberFire(at);
                    CompoundTag saved = new CompoundTag();
                    helper.assertTrue(first.save(saved), "the Regent would not save");
                    first.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK); // unloaded, not sent away: the fire stays
                    helper.assertBlockPresent(Blocks.FIRE, fire);
                    reloaded[0] = EntityType.create(saved, level).orElseThrow(() -> new AssertionError("the Regent would not load"));
                    helper.assertTrue(level.addFreshEntity(reloaded[0]), "the reloaded Regent would not join the level");
                })
                .thenExecuteAfter(SlagRegentEntity.GLOB_FIRE_TICKS / 2, () -> helper.assertBlockPresent(Blocks.FIRE, fire))
                .thenWaitUntil(() -> helper.assertBlockNotPresent(Blocks.FIRE, fire))
                .thenSucceed();
    }
}
