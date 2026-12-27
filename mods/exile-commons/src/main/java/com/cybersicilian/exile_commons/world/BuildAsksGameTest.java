package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real board terms, purse and chest. Isolate the town's storage radius from other shops, as in TownShopGameTest. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BuildAsksGameTest {
    private BuildAsksGameTest() {}

    private static void check(GameTestHelper h, boolean holds, String reason) {
        if (!holds) h.fail(reason);
    }

    @GameTest(template = "empty", batch = "commons_build_orders")
    public static void mealAndFreightBounds(GameTestHelper h) {
        h.assertTrue(CarryRoute.surplus(24, 18, 8, 3, 22) == 6, "home keep");
        h.assertTrue(CarryRoute.surplus(24, 2, 8, 3, 5.5) == 5, "household food floor");
        h.assertTrue(CarryRoute.missing(8, 2, 0) == 6 && CarryRoute.missing(8, 7, 1) == 0, "incoming stock");
        h.assertTrue(CarryRoute.missing(8, 9, 0) == 0, "an old shortage generated a new payment");
        var r = new CarryTransfer.Returning("grain", "minecraft:wheat", 3);
        h.assertTrue(CarryTransfer.Returning.load(r.save()).equals(r), "unreturned units lost on load");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "commons_build_orders")
    public static void twoCarriersOneFundedOrder(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "butcher");
        var town = shop.town();
        var money = shop.market();
        var before = BuildAsks.wanted;
        var receiver = BuildAsks.receive;
        ServerPlayer first = TownShopGameTest.customer(h, 0);
        ServerPlayer second = MockPlayers.join(h, "second_carrier");
        int[] missing = {200};
        int[] paidStock = {0}, space = {200}, actualLimit = {Integer.MAX_VALUE};
        try {
            BuildAsks.wanted = (level, at) -> at == town ? Map.of(Items.STICK, missing[0]) : before.apply(level, at);
            BuildAsks.receive = (level, at, item, amount, simulate) -> {
                if (at != town) return receiver.accept(level, at, item, amount, simulate);
                int n = Math.min(amount, Math.min(space[0], missing[0]));
                if (!simulate) {
                    n = Math.min(n, actualLimit[0]);
                    paidStock[0] += n;
                    space[0] -= n;
                    missing[0] -= n;
                }
                return n;
            };
            second.moveTo(first.getX(), first.getY(), first.getZ(), 0, 0);
            second.getInventory().clearContent();
            ItemStack keepsake = new ItemStack(Items.STICK, 2);
            keepsake.set(DataComponents.CUSTOM_NAME, Component.literal("For the gate"));
            first.getInventory().setItem(0, keepsake);
            first.getInventory().setItem(1, new ItemStack(Items.STICK, 64));
            first.getInventory().setItem(2, new ItemStack(Items.STICK, 64));
            second.getInventory().setItem(0, new ItemStack(Items.STICK, 64));
            money.addTreasury(1_000_000 - money.treasury());
            var old = BuildAsks.postings(first, town).getFirst();
            check(h, old.remaining() == 64 && old.handIn() == 64, "the advertised trip is not one full stack");
            check(h, !BuildAsks.deliver(first, town, old.id(), false), "inspection sold a ready load");
            check(h, first.getInventory().countItem(Items.STICK) == 130 && money.treasury() == 1_000_000
                    && Purse.balance(first) == 0, "a review moved money or goods");
            check(h, paidStock[0] == 0, "preview changed the builder inventory");
            check(h, BuildAsks.deliver(first, town, old.id(), true), "first trip failed");
            check(h, first.getInventory().countItem(Items.STICK) == 66 && keepsake.getCount() == 2,
                    "the board took more than a load or took a named stick");
            check(h, Purse.balance(first) == old.each() * 64 && money.treasury() + Purse.balance(first) == 1_000_000,
                    "the board did not pay the displayed rate");
            check(h, !BuildAsks.deliver(first, town, old.id(), true), "replayed the stale first trip");
            check(h, missing[0] == 136 && paidStock[0] == 64, "first paid delivery disappeared");
            var priced = BuildAsks.postings(first, town).getFirst();
            money.addTreasury(17 * priced.each() - money.treasury());
            check(h, !BuildAsks.deliver(first, town, priced.id(), true), "lower funds silently changed an offer");
            var small = BuildAsks.postings(first, town).getFirst();
            var other = BuildAsks.postings(second, town).getFirst();
            check(h, small.remaining() == 17 && small.handIn() == 17, "unfunded pieces advertised");
            check(h, !BuildAsks.deliver(first, town, small.id() + "0", true), "altered quote accepted");
            check(h, BuildAsks.deliver(first, town, small.id(), true), "funded part refused");
            check(h, !BuildAsks.deliver(second, town, other.id(), true), "second carrier sold to an empty treasury");
            check(h, money.treasury() == 0 && BuildAsks.postings(second, town).isEmpty(), "empty treasury offers");
            check(h, second.getInventory().countItem(Items.STICK) == 64
                    && first.getInventory().countItem(Items.STICK) == 49
                    && Purse.balance(first) == 64 * old.each() + 17 * small.each(), "goods or coins lost");
            ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(new BlockPos(1, 2, 3));
            check(h, paidStock[0] == 81 && chest.countItem(Items.STICK) == 0, "paid goods could be taken and sold again");
            space[0] = 3;
            money.addTreasury(1_000_000);
            var tight = BuildAsks.postings(second, town).getFirst();
            long start = Purse.balance(second);
            check(h, tight.handIn() == 3 && BuildAsks.deliver(second, town, tight.id(), true), "partial space miscounted");
            check(h, paidStock[0] == 84 && second.getInventory().countItem(Items.STICK) == 61
                    && Purse.balance(second) - start == tight.each() * 3, "partial load failed to reconcile");
            check(h, !BuildAsks.postings(second, town).getFirst().ready(), "full store still accepting deliveries");
            space[0] = 100;
            var choice = BuildAsks.postings(second, town).getFirst();
            int smaller = choice.smallerHandIn();
            check(h, smaller == choice.handIn() / 2 && smaller > 0, "smaller choice is not distinct");
            int beforeItems = second.getInventory().countItem(Items.STICK);
            long beforeMoney = Purse.balance(second), beforeTreasury = money.treasury();
            check(h, !BuildAsks.deliver(second, town, choice.smallerId(), false)
                    && !BuildAsks.deliver(second, town, choice.smallerId() + "|half", true)
                    && second.getInventory().countItem(Items.STICK) == beforeItems
                    && Purse.balance(second) == beforeMoney && money.treasury() == beforeTreasury,
                    "review or edited note sold a partial load");
            actualLimit[0] = 2; // the receiver can accept less than its simulation
            check(h, BuildAsks.deliver(second, town, choice.smallerId(), true), "smaller sale failed");
            check(h, second.getInventory().countItem(Items.STICK) == beforeItems - 2
                    && Purse.balance(second) - beforeMoney == 2 * choice.each()
                    && beforeTreasury - money.treasury() == 2 * choice.each(), "actual acceptance did not settle");
            check(h, !BuildAsks.deliver(second, town, choice.smallerId(), true), "smaller sale replayed");
            check(h, !BuildAsks.deliver(second, town, choice.id(), true), "stale full price accepted after a split");
            actualLimit[0] = Integer.MAX_VALUE;
            var split = BuildAsks.postings(second, town).getFirst();
            int kept = split.onHand() - split.smallerHandIn();
            check(h, split.handIn() == 59 && kept == 30 && BuildAsks.deliver(second, town, split.smallerId(), true)
                    && second.getInventory().countItem(Items.STICK) == kept, "seller did not retain the odd piece");
            second.getInventory().clearContent();
            second.getInventory().setItem(0, new ItemStack(Items.STICK, 1));
            var one = BuildAsks.postings(second, town).getFirst();
            check(h, one.handIn() == 1 && one.smallerHandIn() == 0
                    && !BuildAsks.deliver(second, town, one.smallerId(), true), "one item has no smaller sale");
            h.succeed();
        } finally {
            BuildAsks.wanted = before;
            BuildAsks.receive = receiver;
            first.getInventory().clearContent();
            MockPlayers.leave(second);
        }
    }
}
