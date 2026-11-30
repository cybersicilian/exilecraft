package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #181: the rung 5 bosses, summoned and killed, drop their cores (Regent's Ember with Cinderite, the Orrery Gimbal)
 * and set their world flags. The summon items' own conditions (a relit Nether furnace, a thunderstorm peak) are
 * the fight's business; this checks what the kill hands on.
 *
 * <p>Each test runs in its own batch and looks only near where its boss fell: tests in one batch stand a few blocks
 * apart, and one test clearing every item within 24 blocks once swept up the other boss's core before it was counted.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossCoreGameTest {
    private BossCoreGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_core_slag_regent")
    public static void slagRegentDropsEmberAndCinderite(GameTestHelper helper) {
        killAndCheck(helper, FrontierRegistries.SLAG_REGENT::get, SlagRegentEntity.FLAG,
                FrontierRegistries.REGENTS_EMBER.get(), FrontierRegistries.CINDERITE_INGOT.get());
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_core_gale_orrery")
    public static void galeOrreryDropsGimbal(GameTestHelper helper) {
        killAndCheck(helper, FrontierRegistries.GALE_ORRERY::get, GaleOrreryEntity.FLAG,
                FrontierRegistries.ORRERY_GIMBAL.get());
    }

    private static void killAndCheck(GameTestHelper helper, Supplier<? extends EntityType<? extends Mob>> type,
            String flag, Item... cores) {
        ServerLevel level = helper.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        ChunkPos centre = new ChunkPos(BlockPos.containing(at));
        level.setChunkForced(centre.x, centre.z, true);
        Mob boss = type.get().create(level);
        helper.assertTrue(boss != null, "the boss type made no entity");
        boss.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(boss);
        helper.runAtTickTime(2, boss::kill);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(!boss.isAlive(), "the boss survived kill()");
            AABB around = boss.getBoundingBox().inflate(6.0);
            helper.assertTrue(FoundryData.get(level.getServer()).hasFlag(flag), "its death did not set " + flag);
            for (Item core : cores) {
                boolean dropped = !level.getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(core)).isEmpty();
                helper.assertTrue(dropped, "the boss dropped no " + core);
            }
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            level.setChunkForced(centre.x, centre.z, false);
            helper.succeed();
        });
    }
}
