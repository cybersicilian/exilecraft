package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * #181: the rung 5 bosses, summoned and killed, drop their cores (Regent's Ember with Cinderite, the Orrery Gimbal)
 * and set their world flags. The summon items' own conditions (a relit Nether furnace, a thunderstorm peak) are
 * the fight's business; this checks what the kill hands on. #889: the core is the present player's to pick up, and
 * a refight pays that player only the repeat table (Exile Core's boss shares).
 *
 * <p>Each test runs in its own batch and looks only near where its boss fell: tests in one batch stand a few blocks
 * apart, and one test clearing every item within 24 blocks once swept up the other boss's core before it was counted.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossCoreGameTest {
    private BossCoreGameTest() {
    }

    /** What one kill should leave: the core owed to the player (if any), other drops, and items that must not drop. */
    private record Expect(Optional<Item> core, List<Item> drops, List<Item> absent) {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_core_slag_regent")
    public static void slagRegentDropsEmberAndCinderite(GameTestHelper helper) {
        TestPlayer player = spawnPlayer(helper, "regent_test");
        killAndCheck(helper, 2, FrontierRegistries.SLAG_REGENT::get, SlagRegentEntity.FLAG, player,
                new Expect(Optional.of(FrontierRegistries.REGENTS_EMBER.get()),
                        List.of(FrontierRegistries.CINDERITE_INGOT.get()), List.of()),
                () -> finish(helper, player));
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_core_gale_orrery")
    public static void galeOrreryDropsGimbal(GameTestHelper helper) {
        TestPlayer player = spawnPlayer(helper, "orrery_test");
        killAndCheck(helper, 2, FrontierRegistries.GALE_ORRERY::get, GaleOrreryEntity.FLAG, player,
                new Expect(Optional.of(FrontierRegistries.ORRERY_GIMBAL.get()), List.of(), List.of()),
                () -> finish(helper, player));
    }

    /** #889: the same player kills the Orrery twice; the second kill pays copper and membrane, no second gimbal. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_core_refight")
    public static void refightPaysOnlyTheRepeatTable(GameTestHelper helper) {
        TestPlayer player = spawnPlayer(helper, "refight_test");
        Item gimbal = FrontierRegistries.ORRERY_GIMBAL.get();
        Expect first = new Expect(Optional.of(gimbal), List.of(), List.of());
        Expect again = new Expect(Optional.empty(), List.of(Items.COPPER_INGOT, Items.PHANTOM_MEMBRANE), List.of(gimbal));
        killAndCheck(helper, 2, FrontierRegistries.GALE_ORRERY::get, GaleOrreryEntity.FLAG, player, first,
                () -> killAndCheck(helper, 10, FrontierRegistries.GALE_ORRERY::get, GaleOrreryEntity.FLAG, player,
                        again, () -> finish(helper, player)));
    }

    private static TestPlayer spawnPlayer(GameTestHelper helper, String name) {
        return TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))), name);
    }

    private static void finish(GameTestHelper helper, TestPlayer player) {
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * Spawns a boss at tick {@code at} and kills it; three ticks later checks its flag and what lies near where it
     * fell against {@code expect}, clears those items and runs {@code then}.
     */
    private static void killAndCheck(GameTestHelper helper, int at, Supplier<? extends EntityType<? extends Mob>> type,
            String flag, TestPlayer player, Expect expect, Runnable then) {
        ServerLevel level = helper.getLevel();
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        ChunkPos centre = new ChunkPos(BlockPos.containing(pos));
        Mob boss = type.get().create(level);
        helper.assertTrue(boss != null, "the boss type made no entity");
        ChunkHold[] hold = new ChunkHold[1];
        helper.runAtTickTime(at, () -> {
            hold[0] = ChunkHold.around(level, centre, 0).untilEnd(helper);
            boss.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
            level.addFreshEntity(boss);
            boss.kill();
        });
        helper.runAtTickTime(at + 3, () -> {
            helper.assertTrue(!boss.isAlive(), "the boss survived kill()");
            helper.assertTrue(FoundryData.get(level.getServer()).hasFlag(flag), "its death did not set " + flag);
            AABB around = boss.getBoundingBox().inflate(6.0);
            // Cores are counted by owner: any other player standing near (another test's) is paid its own.
            expect.core().ifPresent(core -> {
                long mine = items(level, around, core).stream().filter(e -> ownedBy(e, player)).count();
                helper.assertTrue(mine == 1, "expected one " + core + " for the player, found " + mine);
                helper.assertTrue(items(level, around, core).stream().allMatch(e -> owner(e) != null),
                        "a " + core + " lies free for anyone to pick up");
            });
            expect.drops().forEach(item -> helper.assertTrue(!items(level, around, item).isEmpty(),
                    "the boss dropped no " + item));
            expect.absent().forEach(item -> helper.assertTrue(
                    items(level, around, item).stream().noneMatch(e -> ownedBy(e, player)),
                    "the boss paid the player a second " + item));
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            hold[0].release();
            then.run();
        });
    }

    @Nullable
    private static UUID owner(ItemEntity item) {
        CompoundTag saved = item.saveWithoutId(new CompoundTag());
        return saved.hasUUID("Owner") ? saved.getUUID("Owner") : null;
    }

    private static boolean ownedBy(ItemEntity item, TestPlayer player) {
        return player.getUUID().equals(owner(item));
    }

    private static List<ItemEntity> items(ServerLevel level, AABB around, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(item));
    }
}
