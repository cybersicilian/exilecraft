package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HomeChests;
import com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HomeChestGameTest {
    private HomeChestGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void namedSeatAndCraftRespectTheSameHomeAndLock(GameTestHelper h) {
        var p = MockPlayers.join(h, "tidy_home");
        h.runAfterDelay(1, () -> {
            var data = HouseData.get(p.server);
            var owner = Characters.id(p);
            var origin = h.absolutePos(new BlockPos(2, 2, 2));
            var other = origin.east(2);
            var level = p.serverLevel();
            try {
                p.moveTo(origin.south().getBottomCenter());
                var home = data.claim(owner);
                home.bed = origin.south();
                home.dimension = level.dimension().location().toString();
                int x = origin.getX(), y = origin.getY(), z = origin.getZ();
                int[] bounds = {x - 1, y - 1, z - 1, x + 2, y + 2, z + 1};
                home.rooms = List.of(new HouseData.Room(home.bed, "storage", "test", 1, List.of(), true,
                        bounds, new int[0], RoomReading.NONE, RoomLevels.NONE, RoomCutaway.NONE));
                data.bounds(home, bounds);
                level.setBlockAndUpdate(origin, Blocks.CHEST.defaultBlockState());
                level.setBlockAndUpdate(other, Blocks.CHEST.defaultBlockState());
                var be = level.getBlockEntity(origin);
                var chest = (Container) be;
                var second = (Container) level.getBlockEntity(other);
                var sample = new ItemStack(Items.DIAMOND);
                chest.setItem(0, sample.copyWithCount(3));
                var grid = new SimpleContainer(2);
                var before = List.of(sample, new ItemStack(Items.WATER_BUCKET));
                grid.setItem(1, new ItemStack(Items.BUCKET));
                HomeChests.refill(p, grid, before);
                h.assertTrue(grid.getItem(0).isEmpty() && chest.countItem(Items.DIAMOND) == 3, "missing perk took stock");
                for (var perk : List.of(OddJobsWaveTenPerks.FOUND_IT, OddJobsWaveTenPerks.ASSIGNED_SEATING,
                        OddJobsWaveTenPerks.STOCKTAKE)) ExileSkills.progress(p).restorePerk(perk);
                h.assertTrue(ChestSeats.toggle(p, be, sample), "reserve a chest");
                h.assertTrue(ChestSeats.refuses(second, sample) && !ChestSeats.refuses(chest, sample)
                        && !ChestSeats.refuses(second, new ItemStack(Items.STICK)), "item or destination leaked");
                h.assertTrue(HouseData.House.load(home.save()).seats.equals(home.seats), "seat lost at save");
                var current = LedgerNotes.live(p).stream().filter(n -> n.key().equals("exile_core.tidying.stock")).toList();
                h.assertTrue(current.size() == 1 && current.getFirst().args().get(1).getString().equals("3"), "stock count");
                Locks.fit(level, origin, new LockRecord(UUID.randomUUID(), LockTier.IRON, false, false, 19L));
                HomeChests.refill(p, grid, before);
                h.assertTrue(grid.getItem(0).isEmpty() && chest.countItem(Items.DIAMOND) == 3
                        && LedgerNotes.live(p).stream().noneMatch(n -> n.key().equals("exile_core.tidying.stock")), "locked stock leaked");
                Locks.remove(level, origin);
                HomeChests.refill(p, grid, before);
                HomeChests.refill(p, grid, before);
                h.assertTrue(grid.getItem(0).is(Items.DIAMOND) && grid.getItem(0).getCount() == 1
                        && grid.getItem(1).is(Items.BUCKET) && chest.countItem(Items.DIAMOND) == 2, "resupply or remainder");
                var batch = List.of(sample.copyWithCount(2), before.getLast());
                HomeChests.refill(p, grid, batch);
                h.assertTrue(grid.getItem(0).getCount() == 2 && chest.countItem(Items.DIAMOND) == 1,
                        "a partial stack took more than the spent unit");
                h.assertTrue(ChestSeats.toggle(p, be, sample) && !ChestSeats.refuses(second, sample), "release");
                ChestSeats.toggle(p, be, sample);
                level.setBlockAndUpdate(origin, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(origin, Blocks.CHEST.defaultBlockState());
                h.assertFalse(ChestSeats.refuses(second, sample), "replacement chest inherited a reservation");
            } finally {
                Locks.remove(level, origin);
                data.forget(owner);
                MockPlayers.leave(p);
            }
            h.succeed();
        });
    }
}
