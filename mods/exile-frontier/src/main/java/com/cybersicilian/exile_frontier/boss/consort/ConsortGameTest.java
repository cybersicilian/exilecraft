package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.List;
import java.util.UUID;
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
 * The Gleam Consort's slice 2 (#3147; docs/bosses/12-gleam-consort.md § Tests). Written with the code and never run:
 * no build was allowed in the session that wrote them.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ConsortGameTest {
    private static final int FLOOR = 19;
    /** A gap left in the floor, well inside the rim, for the glaze to fill. */
    private static final BlockPos GAP = new BlockPos(5, -1, 3);

    private ConsortGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "consort_rim")
    public static void theRimRisesTheGapGlazesAndAllOfItGoesBack(GameTestHelper helper) {
        Bed bed = Bed.open(helper);
        BlockPos rim = bed.centre.offset(ConsortArena.RADIUS, 0, 0), gap = bed.centre.offset(GAP);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(bed.consort().rimArena().up(), "the rim never rose");
                    for (int y = 0; y < ConsortArena.RIM; y++) {
                        helper.assertTrue(bed.level.getBlockState(rim.above(y)).is(Blocks.SLIME_BLOCK), "no rim at height " + y);
                    }
                    helper.assertTrue(bed.level.getBlockState(rim.above(ConsortArena.RIM)).isAir(), "the rim stands too tall");
                    helper.assertTrue(bed.level.getBlockState(gap).is(Blocks.PURPLE_STAINED_GLASS), "the gap in the floor wasn't glazed");
                    helper.assertTrue(bed.consort().rimArena().rim(rim), "the rim doesn't know its own block");
                    bed.consort().rimArena().crystallise(bed.level);
                    helper.assertTrue(bed.level.getBlockState(rim).is(Blocks.AMETHYST_BLOCK), "the Veil didn't set the rim to crystal");
                    bed.consort().rimArena().restore(bed.level);
                    helper.assertTrue(bed.level.getBlockState(rim).isAir(), "the rim stayed after the fight");
                    helper.assertTrue(bed.level.getBlockState(gap).isAir(), "the glaze stayed after the fight");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "consort_void")
    public static void nobodyFallsToTheVoid(GameTestHelper helper) {
        Bed bed = Bed.open(helper);
        TestPlayer[] p = new TestPlayer[1];
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> p[0] = TestPlayers.spawn(helper,
                        Vec3.atBottomCenterOf(bed.centre.offset(10, -ConsortArena.VOID - 4, 0)), "consort_void"))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(p[0].getY() >= bed.centre.getY(), "the void kept them");
                    double out = Math.hypot(p[0].getX() - (bed.centre.getX() + 0.5), p[0].getZ() - (bed.centre.getZ() + 0.5));
                    helper.assertTrue(out < ConsortArena.RADIUS - 0.5 && out > ConsortArena.RADIUS - 3.0, "set down " + out + " out, not just inside the rim");
                    helper.assertTrue(!p[0].hits.isEmpty(), "the catch cost nothing");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "consort_placed")
    public static void aBlockSetInsideTheRimIsSpatBack(GameTestHelper helper) {
        Bed bed = Bed.open(helper);
        BlockPos at = bed.centre.offset(6, 0, 6);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    bed.level.setBlock(at, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(bed.consort().rimArena().inside(at), "a block six in isn't inside the rim");
                    bed.consort().rimArena().placed(bed.level, at, null);
                })
                .thenIdle(ConsortArena.SPAT + 3)
                .thenExecute(() -> {
                    helper.assertTrue(bed.level.getBlockState(at).isAir(), "the placed block stayed");
                    helper.assertTrue(!bed.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new AABB(at).inflate(2.0), i -> i.getItem().is(Blocks.COBBLESTONE.asItem())).isEmpty(), "nothing was given back");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "consort_gleamlet")
    public static void aGleamletThatGetsHomeHealsIt(GameTestHelper helper) {
        Bed bed = Bed.open(helper);
        float[] before = new float[1];
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    GleamConsortEntity consort = bed.consort();
                    consort.setHealth(consort.getMaxHealth() * 0.9F);
                    before[0] = consort.getHealth();
                    helper.assertTrue(GleamletEntity.hatch(bed.level, consort, consort.position().add(3.0, 0.0, 0.0)) != null,
                            "no gleamlet hatched");
                })
                .thenWaitUntil(() -> helper.assertTrue(GleamletEntity.of(bed.level, bed.consort()).isEmpty(), "the gleamlet never merged"))
                .thenExecute(() -> helper.assertTrue(bed.consort().getHealth() > before[0], "the merge healed nothing"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "consort_refract")
    public static void aShardThroughAGleamletLeavesAsThree(GameTestHelper helper) {
        Bed bed = Bed.open(helper);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    GleamConsortEntity consort = bed.consort();
                    Vec3 at = consort.position().add(9.0, 0.0, 0.0);
                    helper.assertTrue(GleamletEntity.hatch(bed.level, consort, at) != null, "no gleamlet hatched");
                    GleamShard.loose(bed.level, consort, at.add(-4.0, 0.5, 0.0), new Vec3(1.0, 0.0, 0.0), UUID.randomUUID(),
                            ConsortAttacks.SHARD);
                })
                .thenIdle(8)
                .thenExecute(() -> {
                    int shards = bed.level.getEntitiesOfClass(GleamShard.class, bed.around).size();
                    helper.assertTrue(shards == 3, "one shard through a gleamlet left as " + shards);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "consort_room")
    public static void theCrownWantsAFloor(GameTestHelper helper) {
        Bed bed = Bed.open(helper);
        helper.assertTrue(ConsortArena.room(bed.level, bed.centre, GlazedCrownItem.ROOM), "a whole floor wasn't room enough");
        helper.assertTrue(!ConsortArena.room(bed.level, bed.centre.above(40), GlazedCrownItem.ROOM), "open air was room enough");
        helper.succeed();
    }

    /** A stone floor in the air with one gap in it, and the Consort risen on it as the crown calls it. */
    private record Bed(GameTestHelper helper, ServerLevel level, AABB around, BlockPos centre) {
        static Bed open(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 30, 1));
            Vec3 at = Vec3.atBottomCenterOf(centre);
            AABB around = new AABB(at, at).inflate(48.0);
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 3);
            for (int dx = -FLOOR; dx <= FLOOR; dx++) {
                for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                    if (dx == GAP.getX() && dz == GAP.getZ()) continue;
                    level.setBlock(centre.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            helper.assertTrue(GlazedCrownItem.call(level, null, centre) != null, "no Consort made");
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(GleamConsortEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(GleamletEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(GleamShard.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around).forEach(Entity::discard);
                for (int dx = -FLOOR; dx <= FLOOR; dx++) {
                    for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                        for (int y = -1; y <= ConsortArena.RIM_HOLLOW; y++) {
                            level.setBlock(centre.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
                hold.release();
            });
            return new Bed(helper, level, around, centre);
        }

        GleamConsortEntity consort() {
            List<GleamConsortEntity> all = level.getEntitiesOfClass(GleamConsortEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Consort, found " + all.size());
            return all.get(0);
        }
    }
}
