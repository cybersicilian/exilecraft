package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.wild.GrazerTrack;
import com.cybersicilian.exile.rules.wild.RegionalPopulations.Abundance;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SaltRestGameTest {
    private SaltRestGameTest() {}

    @GameTest(template = "empty", batch = "salt_rest_survival")
    public static void twoOfferingsSpendOnlyOneWheat(GameTestHelper h) {
        var level = h.getLevel();
        var a = MockPlayers.join(h, "lick_first");
        var b = MockPlayers.join(h, "lick_second");
        var cow = ResourceLocation.parse("minecraft:cow");
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        var data = new LickTracks();
        MockPlayers.check(h, List.of(a, b), () -> {
            AnimalPopulations.resetRegion(level, pos, cow);
            try {
                for (var p : List.of(a, b)) {
                    p.moveTo(pos.above().getCenter());
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2));
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                }
                long now = level.getDayTime();
                data.remember(pos.asLong(), new LickTracks.Sign(cow,
                        new GrazerTrack(now - Math.floorMod(now, GrazerTrack.DAY), GrazerTrack.From.EAST)));
                level.setBlockAndUpdate(pos, Blocks.CALCITE.defaultBlockState());
                data.offer(level, pos, a);
                if (a.getMainHandItem().getCount() != 2) return "healthy herd charged";
                var region = AnimalPopulationData.get(level);
                region.recordKills(level, pos, cow, 6, AnimalPopulations.today(level));
                double before = AnimalPopulations.count(level, pos, cow);
                data.offer(level, pos, a);
                data.offer(level, pos, b);
                if (a.getMainHandItem().getCount() != 1 || b.getMainHandItem().getCount() != 2)
                    return "two offerings must cost exactly one wheat";
                if (AnimalPopulations.count(level, pos, cow) != before) return "rest manufactured wildlife";
                return null;
            } finally {
                AnimalPopulations.resetRegion(level, pos, cow);
            }
        });
    }

    @GameTest(template = "empty", batch = "salt_rest_survival")
    public static void aDifferentTrailNeedsAnotherOffer(GameTestHelper h) {
        var a = MockPlayers.join(h, "trail_first");
        var b = MockPlayers.join(h, "trail_second");
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        var cow = ResourceLocation.parse("minecraft:cow");
        var sheep = ResourceLocation.parse("minecraft:sheep");
        var data = new LickTracks();
        MockPlayers.check(h, List.of(a, b), () -> {
            AnimalPopulations.resetRegion(level, pos, cow);
            try {
                var region = AnimalPopulationData.get(level);
                region.recordKills(level, pos, cow, 6, AnimalPopulations.today(level));
                level.setBlockAndUpdate(pos, Blocks.CALCITE.defaultBlockState());
                long now = level.getDayTime(), dawn = now - Math.floorMod(now, GrazerTrack.DAY);
                for (var visitor : List.of(a, b)) {
                    visitor.moveTo(pos.above().getCenter());
                    visitor.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    visitor.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                }
                data.remember(pos.asLong(), new LickTracks.Sign(sheep, new GrazerTrack(dawn, GrazerTrack.From.WEST)));
                data.read(level, pos, a);
                var east = new LickTracks.Sign(cow, new GrazerTrack(dawn, GrazerTrack.From.EAST));
                data.remember(pos.asLong(), east);
                data.read(level, pos, b);
                a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2));
                data.offer(level, pos, a);
                if (a.getMainHandItem().getCount() != 2 || !east.equals(data.find(pos.asLong(), now)))
                    return "a visitor silently paid for another species or rewrote its arrival";
                var west = new LickTracks.Sign(cow, new GrazerTrack(dawn, GrazerTrack.From.WEST));
                data.remember(pos.asLong(), west);
                b.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2));
                data.offer(level, pos, b);
                if (b.getMainHandItem().getCount() != 2 || !west.equals(data.find(pos.asLong(), now)))
                    return "a changed bearing spent another reader's wheat";
                data.offer(level, pos, b);
                data.offer(level, pos, a);
                if (a.getMainHandItem().getCount() != 2 || b.getMainHandItem().getCount() != 1
                        || !data.resting(pos, cow, level.getGameTime()) || data.resting(pos, sheep, level.getGameTime()))
                    return "one refreshed reading should rest only the cattle for one wheat";
                return null;
            } finally {
                AnimalPopulations.resetRegion(level, pos, cow);
            }
        });
    }

    @GameTest(template = "empty", batch = "salt_lick")
    public static void anExcludedSiteCannotHideAnotherInTheSameScan(GameTestHelper h) {
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 2));
        BlockPos near = origin.east(), far = origin.east(5);
        var level = h.getLevel();
        level.setBlockAndUpdate(near, net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState());
        level.setBlockAndUpdate(far, net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState());
        h.assertTrue(near.equals(SaltLicks.findLick(level, origin, 1)), "physical search ignored a nearer site");
        h.assertTrue(far.equals(SaltLicks.findLick(level, origin, 1, pos -> !near.equals(pos))),
                "rested site masked the next eligible site");
        h.assertTrue(near.equals(SaltLicks.findLick(level, origin, 1, pos -> true)), "second species lost its site");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "salt_lick")
    public static void oneDecisionCoversTheSameHerd(GameTestHelper h) {
        var data = new LickTracks();
        var cow = ResourceLocation.parse("minecraft:cow");
        var sheep = ResourceLocation.parse("minecraft:sheep");
        BlockPos a = new BlockPos(2, 61, 3), b = a.east(), far = a.offset(128, 0, 0);
        var sign = new LickTracks.Sign(cow, new GrazerTrack(500, GrazerTrack.From.WEST));
        var freshPage = new LickTracks.Inspection(sign, Abundance.SCARCE, true, false);
        var oldPage = new LickTracks.Inspection(sign, Abundance.SCARCE, false, false);
        h.assertTrue(!freshPage.previewBeforeSpending(null) && oldPage.previewBeforeSpending(null)
                && !oldPage.previewBeforeSpending(oldPage) && !freshPage.equals(oldPage),
                "a short rest spent unseen wheat or required an extra inspection");
        data.remember(a.asLong(), sign);
        data.remember(b.asLong(), sign);
        h.assertFalse(data.begin(a, Abundance.PLENTY, 510, 100), "plentiful herd charged");
        h.assertFalse(data.begin(a, Abundance.GONE, 510, 100), "absent herd charged");
        h.assertTrue(data.begin(a, Abundance.THINNING, 510, 100), "first rest rejected");
        h.assertTrue(data.resting(b, cow, 101), "adjacent salt still draws the herd");
        h.assertFalse(data.resting(b, sheep, 101) || data.resting(far, cow, 101), "another herd affected");
        h.assertFalse(data.begin(b, Abundance.SCARCE, 510, 102), "second visitor extended the day");
        h.assertFalse(data.remember(a.asLong(), sign), "duplicate track refreshed a payment");
        var registry = h.getLevel().registryAccess();
        var saved = data.save(new CompoundTag(), registry);
        var copy = LickTracks.load(saved, registry);
        h.assertTrue(copy.resting(a, cow, 24_099), "rest lost on load");
        h.assertFalse(copy.resting(a, cow, 24_100), "rest extended at expiry");
        h.assertFalse(copy.begin(b, Abundance.SCARCE, 510, 24_101), "frozen calendar reused old evidence");
        h.assertTrue(copy.find(a.asLong(), 510).track().equals(sign.track()), "direction or date changed");
        h.assertFalse(LickTracks.load(saved, registry).resting(a, cow, 99), "rollback created a future rest");
        copy.remember(b.asLong(), new LickTracks.Sign(cow, new GrazerTrack(12_000, GrazerTrack.From.SOUTH)));
        var faded = LickTracks.load(copy.save(new CompoundTag(), registry), registry);
        h.assertTrue(faded.begin(b, Abundance.SCARCE, 36_000, 24_102), "first faded tick refused");
        var shortRest = LickTracks.load(faded.save(new CompoundTag(), registry), registry);
        h.assertTrue(shortRest.resting(a, cow, 36_101) && !shortRest.resting(a, cow, 36_102),
                "ten-minute regional rest changed after reload");
        h.assertFalse(shortRest.begin(b, Abundance.THINNING, 36_001, 36_103), "a second rest used a spent sign");
        var older = saved.copy();
        older.getList("rests", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).remove("duration");
        var fullRest = LickTracks.load(older, registry);
        h.assertTrue(fullRest.resting(b, cow, 24_099) && !fullRest.resting(b, cow, 24_100),
                "older rests must retain their full span");
        h.assertTrue(copy.begin(b, Abundance.SCARCE, 35_999, 24_103), "last fresh tick refused");
        h.assertTrue(copy.find(b.asLong(), 59_999) != null && copy.find(b.asLong(), 60_000) == null,
                "normal evidence expiry changed");
        h.succeed();
    }
}
