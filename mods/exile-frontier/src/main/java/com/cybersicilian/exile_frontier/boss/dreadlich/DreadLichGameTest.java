package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Dread Lich's dissolve (docs/bosses/28-dread-lich.md § Phase 2; #3106): with every lit grave's lid shut as it
 * settles he re-forms Unmade; with a lit grave left open he re-forms whole. Each test lays a stone court 21 across
 * (the nine pits are dug out of it) and takes it up again after.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DreadLichGameTest {
    private static final int COURT = 10;

    private DreadLichGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "lich_unmade")
    public static void shutLidsLeaveHimUnmade(GameTestHelper helper) {
        Court court = Court.open(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(court.lich().graves().placed(), "the graves were never dug"))
                .thenExecute(() -> court.lich().dissolveForTest())
                .thenIdle(DreadLichEntity.ONE_LIT + 2)
                .thenExecute(() -> {
                    List<Integer> lit = court.lich().litForTest();
                    helper.assertFalse(lit.isEmpty(), "no grave lit by the one-lit mark");
                    for (int g : lit) court.shut(g);
                })
                .thenWaitUntil(() -> helper.assertFalse(court.lich().dissolving(), "he never re-formed"))
                .thenExecute(() -> helper.assertTrue(court.lich().unmade(), "every lit lid shut, yet he re-formed whole"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "lich_whole")
    public static void openLidLetsHimReformWhole(GameTestHelper helper) {
        Court court = Court.open(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(court.lich().graves().placed(), "the graves were never dug"))
                .thenExecute(() -> court.lich().dissolveForTest())
                .thenWaitUntil(() -> helper.assertFalse(court.lich().dissolving(), "he never re-formed"))
                .thenExecute(() -> helper.assertFalse(court.lich().unmade(), "a lit grave stood open, yet he is Unmade"))
                .thenSucceed();
    }

    private record Court(GameTestHelper helper, ServerLevel level, AABB around, BlockPos floor) {
        static Court open(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos floor = helper.absolutePos(new BlockPos(1, 2, 1));
            Vec3 at = Vec3.atBottomCenterOf(floor);
            AABB around = new AABB(at, at).inflate(32.0);
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(floor), 2);
            for (int dx = -COURT; dx <= COURT; dx++) {
                for (int dz = -COURT; dz <= COURT; dz++) {
                    for (int y = -3; y <= -1; y++) level.setBlock(floor.offset(dx, y, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            DreadLichEntity lich = FrontierRegistries.DREAD_LICH.get().create(level);
            helper.assertTrue(lich != null, "no Dread Lich made");
            lich.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            lich.setCentre(floor);
            level.addFreshEntity(lich);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(DreadLichEntity.class, around).forEach(Entity::discard);
                for (int dx = -COURT; dx <= COURT; dx++) {
                    for (int dz = -COURT; dz <= COURT; dz++) {
                        for (int y = -3; y <= 1; y++) level.setBlock(floor.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                hold.release();
            });
            return new Court(helper, level, around, floor);
        }

        DreadLichEntity lich() {
            List<DreadLichEntity> all = level.getEntitiesOfClass(DreadLichEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Dread Lich, found " + all.size());
            return all.get(0);
        }

        /** A lid over grave {@code g}: a stone block in its mouth. */
        void shut(int g) {
            BlockPos mouth = BlockPos.containing(lich().graves().at(g)).below();
            level.setBlock(mouth, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
