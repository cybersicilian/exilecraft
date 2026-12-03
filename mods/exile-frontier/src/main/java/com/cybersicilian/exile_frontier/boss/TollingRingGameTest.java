package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #9 playtest, headless: the Cracked Tuning Fork calls the Tolling Ring at night under open sky, with a boss bar;
 * its tolls hit a player on the ground and miss one in the air; at half health four bells break off.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TollingRingGameTest {
    private TollingRingGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void forkSummonsRingThatTollsAndSplits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setDayTime(18000L);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
        TestPlayer grounded = TestPlayers.spawn(helper, at, "ring_grounded");
        TestPlayer jumping = TestPlayers.spawn(helper, at.add(2, 0, 0), "ring_jumping");
        grounded.setOnGround(true);
        jumping.setOnGround(false);
        AABB around = new AABB(at, at).inflate(64.0);
        // A real player keeps the chunks around them ticking; the GameTest only keeps its own, and the Ring
        // orbits out of those, so hold the arena's chunks for the length of the test.
        net.minecraft.world.level.ChunkPos centre = new net.minecraft.world.level.ChunkPos(BlockPos.containing(at));
        setArenaForced(level, centre, true);

        // isNight() follows the sky darkness, which the level recomputes on its next tick.
        helper.runAtTickTime(3, () -> {
            ItemStack fork = new ItemStack(FrontierRegistries.CRACKED_TUNING_FORK.get());
            grounded.setItemInHand(InteractionHand.MAIN_HAND, fork);
            fork.use(level, grounded, InteractionHand.MAIN_HAND);
            helper.assertTrue(fork.isEmpty(), "the fork was not used up (night " + level.isNight()
                    + ", sky " + level.canSeeSky(grounded.blockPosition().above()) + ")");
            List<TollingRingEntity> rings = level.getEntitiesOfClass(TollingRingEntity.class, around);
            helper.assertTrue(rings.size() == 1, "expected one Tolling Ring, found " + rings.size());
            TollingRingEntity ring = rings.get(0);
            ring.startSeenByPlayer(grounded);
            // bossBar() is package-private on FrontierBoss, which the Ring now reaches through PartedBoss (boss.parts).
            ServerBossEvent bar = ((FrontierBoss) ring).bossBar();
            helper.assertTrue(bar.isVisible() && bar.getPlayers().contains(grounded),
                    "the Ring's boss bar is not shown to a player who sees it");
        });
        // A phase-one toll comes every 70 ticks; by tick 80 one has landed.
        helper.runAtTickTime(80, () -> {
            TollingRingEntity r = level.getEntitiesOfClass(TollingRingEntity.class, around).stream().findFirst().orElse(null);
            helper.assertTrue(grounded.getHealth() < grounded.getMaxHealth(), "a toll did not hit the grounded player (hits "
                    + grounded.hits.size() + ", "
                    + level.getDifficulty() + ", ring " + (r == null ? "gone" : r.position() + " target " + r.getTarget())
                    + ", player " + grounded.position() + " ground " + grounded.onGround() + ")");
            helper.assertTrue(jumping.getHealth() == jumping.getMaxHealth(), "a toll hit the airborne player");
            TollingRingEntity ring = level.getEntitiesOfClass(TollingRingEntity.class, around).get(0);
            ring.setHealth(ring.getMaxHealth() / 2.0F - 1.0F);
        });
        helper.runAtTickTime(84, () -> {
            TollingRingEntity ring = level.getEntitiesOfClass(TollingRingEntity.class, around).get(0);
            int bells = level.getEntitiesOfClass(TollingBellEntity.class, around).size();
            helper.assertTrue(ring.phase() == 2, "the Ring is still in phase " + ring.phase() + " at half health");
            helper.assertTrue(bells == 4, "expected four bells at half health, found " + bells);
            level.getEntitiesOfClass(TollingBellEntity.class, around).forEach(net.minecraft.world.entity.Entity::discard);
            ring.discard();
            TestPlayers.remove(grounded);
            TestPlayers.remove(jumping);
            setArenaForced(level, centre, false);
            helper.succeed();
        });
    }

    private static void setArenaForced(ServerLevel level, net.minecraft.world.level.ChunkPos centre, boolean forced) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setChunkForced(centre.x + dx, centre.z + dz, forced);
            }
        }
    }
}
