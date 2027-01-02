package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Recurrence;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1962's done-when: a charger wakes with star matter, four keys load, and the shot sets the flag and posts the event
 * the rift hangs on (#3200). Cradles are built in the test's own space; the structure check is the event handler's
 * and is not exercised here. Each test puts the world flag back as it found it.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CannonGameTest {
    private CannonGameTest() {
    }

    /** The firing rule's order: crown, then lens, then four different keys, then a day's cooling. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theCannonNeedsCrownLensKeysAndCooling(GameTestHelper helper) {
        Set<CannonKey> all = EnumSet.allOf(CannonKey.class);
        Set<CannonKey> three = EnumSet.of(CannonKey.MOTION, CannonKey.HEAT, CannonKey.CURRENT);
        long never = Long.MIN_VALUE;
        helper.assertTrue(CannonShot.missing(false, true, all, 0, never).orElse(null) == CannonShot.Missing.CROWN,
                "the frame fired off the crown");
        helper.assertTrue(CannonShot.missing(true, false, all, 0, never).orElse(null) == CannonShot.Missing.LENS,
                "the frame fired without the lens");
        helper.assertTrue(CannonShot.missing(true, true, three, 0, never).orElse(null) == CannonShot.Missing.KEYS,
                "the frame fired on three keys");
        helper.assertTrue(CannonShot.missing(true, true, all, 100, 0).orElse(null) == CannonShot.Missing.COOLING,
                "the gun fired again the same night");
        helper.assertTrue(CannonShot.missing(true, true, all, 0, never).isEmpty(), "a charged gun refused to fire");
        helper.assertTrue(CannonShot.missing(true, true, all, CannonShot.COOLING, 0).isEmpty(),
                "a cooled gun refused to fire");
        helper.succeed();
    }

    /** Wake a cradle with star matter (or by hand when no star matter is in this test world), load four keys, fire. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fourKeysFireTheCannon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CannonData data = CannonData.get(level.getServer());
        FoundryData flags = FoundryData.get(level.getServer());
        boolean wasFired = flags.hasFlag(CannonShot.FLAG);
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))),
                "cannon_test");
        Heard heard = new Heard();
        NeoForge.EVENT_BUS.register(heard);
        List<BlockPos> cradles = new ArrayList<>();
        try {
            CannonKey[] keys = CannonKey.values();
            for (int i = 0; i < keys.length; i++) {
                BlockPos cradle = helper.absolutePos(new BlockPos(1 + i * 3, 2, 3));
                cradles.add(cradle);
                buildCradle(level, cradle);
                helper.assertTrue(CannonChargers.isCradle(level, cradle), "the test cradle is not a charger's shape");

                ItemStack key = CannonChargers.keyStack(keys[i]);
                CannonChargers.use(level, player, cradle, key);
                helper.assertFalse(data.charger(cradle).loaded(), "a sleeping charger took a key");

                ItemStack matter = starMatter();
                if (matter.isEmpty()) {
                    data.wake(cradle);
                } else {
                    helper.assertTrue(CannonChargers.use(level, player, cradle, matter) == InteractionResult.SUCCESS,
                            "star matter did nothing to the charger");
                }
                helper.assertTrue(data.charger(cradle).awake(), "the charger did not wake");

                CannonChargers.use(level, player, cradle, key);
                helper.assertTrue(data.charger(cradle).key().orElse(null) == keys[i], "the woken charger refused its key");
                helper.assertTrue(level.getBlockState(cradle.above()).is(Blocks.END_ROD), "the loaded charger shows no light");
            }
            Set<CannonKey> loaded = CannonData.keys(data.loadedNear(cradles.get(0), CannonChargers.REACH));
            helper.assertTrue(loaded.size() == keys.length, "four keys did not charge the gun");

            flags.clearFlag(CannonShot.FLAG);
            BlockPos muzzle = CannonShot.muzzle(Set.copyOf(cradles), cradles.get(0));
            CannonShot.fire(level, muzzle, player);
            helper.assertTrue(flags.hasFlag(CannonShot.FLAG), "the shot did not set " + CannonShot.FLAG);
            helper.assertTrue(heard.shots == 1 && heard.first, "the shot did not post its first-shot event");
        } finally {
            NeoForge.EVENT_BUS.unregister(heard);
            cradles.forEach(data::forget);
            if (wasFired) flags.setFlag(CannonShot.FLAG);
            else flags.clearFlag(CannonShot.FLAG);
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyARealChargerCanTakeAStarseed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        buildCradle(level, pos);
        CannonFeed feed = new CannonFeed(level, pos);
        ItemStack other = new ItemStack(CannonRegistry.INFINITE_POTENTIAL.get());
        helper.assertFalse(feed.isItemValid(0, other), "a product cannot start a second run");
        helper.assertTrue(feed.insertItem(0, other, false).getCount() == 1, "wrong items stay with the sender");
        BuiltInRegistries.ITEM.getOptional(Recurrence.STARSEED).ifPresent(item -> {
            ItemStack seeds = new ItemStack(item, 2);
            helper.assertTrue(feed.isItemValid(0, seeds), "the feed recognizes the Starseed");
            helper.assertTrue(feed.insertItem(0, seeds, true).getCount() == 2, "simulation rejects an offsite cradle");
            helper.assertTrue(feed.insertItem(0, seeds, false).getCount() == 2, "no seed is lost off the crown");
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void socketsRetainTheirOwnersAndRecoverOnce(GameTestHelper helper) {
        var ingot = BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("avaritia:infinity_ingot"));
        if (ingot.isEmpty()) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var cradle = helper.absolutePos(new BlockPos(3, 2, 3));
        var a = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(cradle.north()), "socket_a");
        var b = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(cradle.south()), "socket_b");
        try {
            var bank = new CannonTrials();
            var first = new ItemStack(ingot.get(), 2);
            var second = new ItemStack(ingot.get());
            var west = net.minecraft.core.Direction.WEST;
            var east = net.minecraft.core.Direction.EAST;
            helper.assertTrue(bank.exchange(a, cradle, west, first).consumesAction() && first.getCount() == 1,
                    "only one ingot enters a socket");
            helper.assertFalse(bank.exchange(b, cradle, west, second).consumesAction(), "an occupied socket rejects a second ingot");
            helper.assertTrue(bank.exchange(b, cradle, east, second).consumesAction() && second.isEmpty(), "second owner fits another socket");
            var saved = bank.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            var loaded = CannonTrials.load(saved, level.registryAccess());
            helper.assertTrue(loaded.mask(cradle) == 5 && loaded.mask(cradle.east()) == 0, "only the original cradle remembers its challenges");
            helper.assertFalse(loaded.exchange(b, cradle, west, ItemStack.EMPTY).consumesAction(), "the other owner cannot withdraw");
            helper.assertTrue(loaded.exchange(a, cradle, west, ItemStack.EMPTY).consumesAction(), "the installer recovers the ingot");
            helper.assertFalse(loaded.exchange(a, cradle, west, ItemStack.EMPTY).consumesAction(), "no duplicate recovery");
            helper.assertTrue(loaded.exchange(b, cradle, east, ItemStack.EMPTY).consumesAction() && loaded.mask(cradle) == 0,
                    "the final removal restores standard difficulty");
        } finally {
            TestPlayers.remove(a);
            TestPlayers.remove(b);
        }
        helper.succeed();
    }

    private static void buildCradle(ServerLevel level, BlockPos cradle) {
        level.setBlockAndUpdate(cradle.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        level.setBlockAndUpdate(cradle, Blocks.LODESTONE.defaultBlockState());
        level.setBlockAndUpdate(cradle.east(), Blocks.WAXED_OXIDIZED_CHISELED_COPPER.defaultBlockState());
        level.setBlockAndUpdate(cradle.west(), Blocks.WAXED_OXIDIZED_CHISELED_COPPER.defaultBlockState());
        level.setBlockAndUpdate(cradle.above(), Blocks.AIR.defaultBlockState());
    }

    private static ItemStack starMatter() {
        return BuiltInRegistries.ITEM.getTag(CannonRegistry.STAR_MATTER)
                .flatMap(set -> set.stream().findFirst())
                .map(h -> new ItemStack(h.value()))
                .orElse(ItemStack.EMPTY);
    }

    /** Listens for the shot while the test runs. */
    public static final class Heard {
        int shots;
        boolean first;

        @SubscribeEvent
        public void on(StellarCannonFiredEvent e) {
            shots++;
            first = e.first();
        }
    }
}
