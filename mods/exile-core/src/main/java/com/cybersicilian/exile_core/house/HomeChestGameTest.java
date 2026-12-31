package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.BlockHitResult;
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
    public static void onlyTheVisitorWhoTookBeadsIsReported(GameTestHelper h) {
        var host = MockPlayers.join(h,"watch_home");
        var visitor = MockPlayers.join(h,"watch_guest");
        var taker = MockPlayers.join(h,"watch_take");
        MockPlayers.check(h,List.of(host,visitor,taker),() -> {
            var data = HouseData.get(host.server);
            var owner = Characters.id(host);
            var local = new BlockPos(2,2,2);
            var at = h.absolutePos(local);
            try {
                h.setBlock(local, Blocks.CHEST);
                if (!(h.getLevel().getBlockEntity(at) instanceof Container box)) return "no chest";
                var home = data.claim(owner);
                home.dimension = host.level().dimension().location().toString();
                home.bed = at.below();
                int x = at.getX(), y = at.getY(), z = at.getZ();
                int[] bounds = {x-1,y-1,z-1,x+1,y+1,z+1};
                home.rooms = List.of(new HouseData.Room(at,"storage","test",1,List.of(),true,
                        bounds,new int[0],RoomReading.NONE,RoomLevels.NONE,RoomCutaway.NONE));
                data.bounds(home,bounds);
                ExileSkills.progress(host).restorePerk("hoarding.jealous");
                var beads = Purse.coin(Purse.Kind.GARNET, 16);
                if (Purse.value(beads) != 1) return "expected the paired garnet bead tag";
                box.setItem(0,beads);
                long balance = Purse.balance(taker);
                for (var player : List.of(visitor,taker)) {
                    player.moveTo(at.south().getBottomCenter());
                    player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                    player.gameMode.useItemOn(player,h.getLevel(),ItemStack.EMPTY,InteractionHand.MAIN_HAND,
                            new BlockHitResult(at.getCenter(),Direction.SOUTH,at,false));
                    if (!(player.containerMenu instanceof ChestMenu)) return "visitor did not open shared chest";
                }
                taker.containerMenu.clicked(0,0,ClickType.QUICK_MOVE,taker);
                visitor.closeContainer();
                if (!home.watch.drain().isEmpty()) return "idle visitor was blamed";
                if (!box.getItem(0).isEmpty() || Purse.balance(taker)-balance != 16) return "beads missed purse";
                taker.closeContainer();
                var reloaded = HouseData.House.load(home.save());
                var messages = reloaded.watch.drain();
                if (messages.size() != 1 || !messages.getFirst().contains(Characters.name(taker))
                        || !messages.getFirst().contains("16 ×") || !messages.getFirst().contains(at.toShortString()))
                    return "missing taker, quantity or location";
                if (!reloaded.watch.drain().isEmpty()) return "duplicate notice";
                var old = home.save();
                old.remove("watch");
                if (HouseData.House.load(old).watch.enabled()) return "legacy home created a subscription";
                return null;
            } finally {
                visitor.closeContainer();
                taker.closeContainer();
                data.forget(owner);
            }
        });
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void reserveReturnsOnlyTheItemLeftAtHome(GameTestHelper h) {
        var p = MockPlayers.join(h,"reserve_home");
        var q = MockPlayers.join(h,"reserve_other");
        MockPlayers.check(h,List.of(p,q),() -> {
            var data = HouseData.get(p.server);
            var owner = Characters.id(p);
            var at = h.absolutePos(new BlockPos(2,2,2));
            try {
                var house = data.claim(owner);
                house.dimension = p.level().dimension().location().toString();
                house.bed = at;
                int x = at.getX(), y = at.getY(), z = at.getZ();
                int[] bounds = {x-1,y-1,z-1,x+1,y+1,z+1};
                house.rooms = List.of(new HouseData.Room(at,"storage","test",1,List.of(),true,
                        bounds,new int[0],RoomReading.NONE,RoomLevels.NONE,RoomCutaway.NONE));
                data.bounds(house,bounds);
                for (var player : List.of(p,q)) {
                    player.moveTo(at.getBottomCenter());
                    ExileSkills.progress(player).restorePerk("hoarding.just_in_case");
                }
                var tool = new ItemStack(Items.IRON_PICKAXE);
                tool.setDamageValue(11);
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                p.setItemInHand(hand,tool.copy());
                if (!com.cybersicilian.exile_core.skills.HoardStock.reserve(p) || !p.getMainHandItem().isEmpty())
                    return "the real item must leave your hand";
                if (com.cybersicilian.exile_core.skills.HoardStock.reserve(q)) return "another character drew the reserve";
                p.moveTo(at.offset(5,0,0).getBottomCenter());
                if (!com.cybersicilian.exile_core.skills.HoardStock.reserve(p) || !ItemStack.matches(tool,p.getMainHandItem()))
                    return "the same worn tool should come back";
                if (com.cybersicilian.exile_core.skills.HoardStock.reserve(p)) return "deposited away from home";
                p.moveTo(at.getBottomCenter());
                if (!com.cybersicilian.exile_core.skills.HoardStock.reserve(p)
                        || com.cybersicilian.exile_core.skills.HoardStock.reserve(p)) return "second withdrawal on the same day";
                return null;
            } finally {
                data.forget(owner);
            }
        });
    }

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
