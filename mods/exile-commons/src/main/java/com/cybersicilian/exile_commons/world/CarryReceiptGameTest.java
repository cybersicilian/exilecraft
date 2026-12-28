package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarryReceiptGameTest {
    private CarryReceiptGameTest() {}

    @GameTest(template = "empty", batch = "parcel_consent")
    public static void countANewLoadAcrossRestart(GameTestHelper h) {
        var shelves = new StoreCount();
        var empty = new net.minecraft.nbt.CompoundTag();
        shelves.read(empty);
        h.assertTrue(shelves.reconcile(java.util.Map.of("meat", 4L)).isEmpty(), "legacy stock became a debt");
        shelves.moved("grain", 5);
        shelves.moved("meat", -2);
        h.assertTrue(!shelves.seen("grain", 1), "partial look hid a missing shipment");
        shelves.write(empty);
        var next = new StoreCount();
        next.read(empty);
        h.assertTrue(next.required("grain", 5, 2) == 2 && next.required("grain", 6.9, 2) == 1
                && next.required("grain", 7, 2) == 0 && next.required("flour", 2, 2) == 0,
                "an unloaded shelf became workshop goods or genuine workshop sales were blocked");
        var held = java.util.Map.of("grain", 2L, "meat", 2L);
        h.assertTrue(next.reconcile(held).equals(java.util.Map.of("grain", 3L)), "missed loss or charged a sale");
        h.assertTrue(next.reconcile(held).isEmpty(), "charged a loss twice");
        next.moved("grain", -2);
        next.moved("flour", -20);
        next.moved("flour", 3);
        h.assertTrue(next.reconcile(java.util.Map.of()).equals(java.util.Map.of("meat", 2L, "flour", 3L)),
                "an old withdrawal cancelled a new load");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "parcel_stock")
    public static void olderTownKeepsItsOpeningStockAcrossPeriodsOfPartialLoading(GameTestHelper h) {
        for (long visible : new long[]{0, 4, 10}) {
            var tag = new net.minecraft.nbt.CompoundTag();
            var town = new StoreCount();
            town.read(tag);
            town.opening(java.util.Set.of(1L), false, java.util.Map.of("grain", visible), java.util.Map.of("grain", 10.0));
            town.moved("grain", 5);
            town.write(tag);
            town = new StoreCount();
            town.read(tag);
            h.assertTrue(town.covered(1L) && !town.surveyed(), "lost partial opening on reload");
            town.opening(java.util.Set.of(1L), false, java.util.Map.of("grain", 12L), java.util.Map.of("grain", 15.0));
            town.opening(java.util.Set.of(2L), true, java.util.Map.of("grain", 10L - visible), java.util.Map.of("grain", 15.0));
            var left = java.util.Map.of("grain", 12L);
            h.assertTrue(town.reconcile(left).equals(java.util.Map.of("grain", 3L)), "old stock masked a loss");
            town.write(tag);
            town.read(tag);
            h.assertTrue(town.surveyed() && !town.covered(1L) && town.reconcile(left).isEmpty(), "double charge");
            town.moved("grain", -12);
            town.write(tag);
            town.read(tag);
            h.assertTrue(town.surveyed() && town.reconcile(java.util.Map.of()).isEmpty(), "empty shelf forgot survey");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "parcel_stock")
    public static void openingDoesNotReuseChangedBookCredit(GameTestHelper h) {
        // A move between columns is not freight. The initial five shelf
        // units already accounted for the town's whole opening balance.
        var shifted = new StoreCount();
        var five = java.util.Map.of("grain", 5L);
        shifted.opening(java.util.Set.of(8L), false, five, java.util.Map.of("grain", 5.0));
        var checkpoint = new net.minecraft.nbt.CompoundTag();
        shifted.write(checkpoint);
        shifted = new StoreCount();
        shifted.read(checkpoint);
        shifted.opening(java.util.Set.of(9L), true, five, java.util.Map.of("grain", 10.0));
        h.assertTrue(shifted.reconcile(five).isEmpty(), "new workshop credit counted a moved sack twice");
        for (boolean together : new boolean[]{false, true}) {
            var shelf = new StoreCount();
            var books = java.util.Map.of("grain", 10.0);
            shelf.opening(java.util.Set.of(1L), false, five, books);
            shelf.write(checkpoint);
            shelf.read(checkpoint);
            shelf.opening(java.util.Set.of(2L), true, five, books);
            if (together) shelf.seen("grain", 10L);
            shelf.write(checkpoint); // surveyed, but no census yet
            shelf.read(checkpoint);
            var loss = shelf.reconcile(five);
            h.assertTrue(together ? loss.equals(five) : loss.isEmpty(),
                    "two sightings of one sack treated like two sacks seen together");
            h.assertTrue(shelf.reconcile(five).isEmpty(), "moved sack charged twice");
        }
        var limited = new StoreCount();
        limited.opening(java.util.Set.of(1L), false, five, java.util.Map.of("grain", 10.0));
        limited.moved("grain", 1);
        limited.opening(java.util.Set.of(2L), true, five, java.util.Map.of("grain", 11.0));
        h.assertTrue(limited.reconcile(five).equals(java.util.Map.of("grain", 1L)),
                "a single delivery justified a larger unproven loss");


        var tag = new net.minecraft.nbt.CompoundTag();
        var count = new StoreCount();
        count.opening(java.util.Set.of(1L), false, java.util.Map.of("grain", 5L), java.util.Map.of("grain", 10.0));
        count.moved("grain", 5); // partial freight receipt; five of these are later stolen
        count.moved("grain", -2); // a real withdrawal, already charged elsewhere
        count.write(tag);
        count = new StoreCount();
        count.read(tag);
        count.opening(java.util.Set.of(2L), true, java.util.Map.of("grain", 5L), java.util.Map.of("grain", 8.0));
        h.assertTrue(count.reconcile(java.util.Map.of("grain", 8L)).equals(java.util.Map.of("grain", 5L)),
                "a later opening masked freight lost while the books changed");
        count.write(tag);
        count.read(tag);
        h.assertTrue(count.reconcile(java.util.Map.of("grain", 8L)).isEmpty(), "loss charged twice after reload");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "parcel_stock")
    public static void aLotKeepsItsMarksAndCanSpanCuts(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "butcher");
        BlockPos box = new BlockPos(1, 2, 3);
        BlockPos at = h.absolutePos(box);
        var stock = com.cybersicilian.exile_core.api.ExileServices.stockpiles();
        var chest = (ChestBlockEntity) h.getBlockEntity(box);
        chest.clearContent();
        var before = StoreKeeping.held(h.getLevel(), shop.town()).orElseThrow();
        ItemStack cured = new ItemStack(Items.BEEF, 2);
        cured.set(com.cybersicilian.exile_core.food.ExileFood.CURED.get(), net.minecraft.util.Unit.INSTANCE);
        chest.setItem(0, cured);
        chest.setItem(1, new ItemStack(Items.BEEF));
        chest.setItem(2, new ItemStack(Items.PORKCHOP, 6));
        long[] surveyed = {0L};
        h.assertTrue(stock.visitNewFixed(h.getLevel(), at, at, at::equals, (sample, units) -> surveyed[0] += units)
                && surveyed[0] == 0, "counted a covered chest twice");
        h.assertTrue(stock.visitNewFixed(h.getLevel(), at, at, pos -> false, (sample, units) -> surveyed[0] += units)
                && surveyed[0] == 9, "missed a newly available chest");
        String stores = com.cybersicilian.exile_commons.town.Settlement.STORES;
        var held = StoreKeeping.held(h.getLevel(), shop.town()).orElseThrow();
        h.assertTrue(held.getOrDefault(stores, 0L) - before.getOrDefault(stores, 0L) == 2
                && held.getOrDefault("meat", 0L) - before.getOrDefault("meat", 0L) == 7,
                "the census stripped the cured mark");
        java.util.function.Predicate<ItemStack> raw = item -> com.cybersicilian.exile_commons.economy.EconomyData
                .commodityFor(item).filter(c -> c.id().equals("meat")).isPresent();
        h.assertTrue(stock.takeFixed(h.getLevel(), at, at, raw, 6, true).getCount() == 1,
                "a single stack combined different items");
        h.assertTrue(stock.withdrawFixed(h.getLevel(), at, at, raw, 6, true) == 6
                && chest.getItem(1).getCount() == 1 && chest.getItem(2).getCount() == 6, "preview lost a cut");
        h.assertTrue(stock.withdrawFixed(h.getLevel(), at, at, raw, 6, false) == 6
                && chest.getItem(1).isEmpty() && chest.getItem(2).getCount() == 1
                && chest.getItem(0).getCount() == 2, "sale failed or moved preserved goods");
        var room = new SettlementData.Town.PlacedRoom("shop", at.west(), at.east(), false);
        h.assertTrue(TownStock.inside(room, at, at.east()).orElseThrow().min().equals(at)
                && TownStock.inside(room, at.east(2), at.east(3)).isEmpty(), "room crossed the census boundary");
        h.succeed();
    }

    private static String promise(ServerPlayer who, TownShopGameTest.Shop1 shop, String name, int units, long pay) {
        var giver = UUID.randomUUID();
        Ask ask = new Ask(Ask.Kind.DELIVERY, "across:" + name, giver, UUID.randomUUID(), "grain", units, 0,
                WorldCalendar.today(who.server) + 2, 3);
        var route = new Errand(ask, shop.town().settlement.id, shop.person().id,
                pay, 2, 4, 0, 0, null, List.of(), List.of());
        var terms = new Errands.Parcel("minecraft:wheat", shop.town().dimension,
                shop.town().center.asLong(), pay, 2, List.of());
        Errands.get(who.server).promise(Characters.id(who), route, name, terms);
        return ask.id();
    }

    private static String show(ServerPlayer who, TownspersonEntity receiver) {
        Talk.Option choice = TownErrands.option(who, receiver).orElseThrow();
        Talk.open(who, receiver, Component.literal("Check shipment"), List.of(choice));
        return choice.id();
    }

    private static String takePage(ServerPlayer player, TownspersonEntity giver, Errand offer) {
        var button = CarryTalk.takeButton(player, giver, offer, List.of());
        Talk.open(player, giver, Component.literal("Review this offer"), List.of(button));
        return button.id();
    }

    /** A closed or displaced Take must never select a later job, even from the same speaker. */
    @GameTest(template = "empty", batch = "parcel_consent")
    public static void oneTakeOneShownErrand(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "herder");
        var giver = shop.entity();
        ServerPlayer p = MockPlayers.join(h, "parcel_offer");
        MockPlayers.check(h, List.of(p), () -> {
            p.moveTo(giver.position());
            p.getInventory().clearContent();
            shop.person().purse = 100;
            shop.market().setStock("grain", 0);
            var previous = TownHopes.good;
            TownHopes.good = (s, person) -> person == shop.person() ? java.util.Optional.of("grain")
                    : previous.apply(s, person);
            try {
                var book = Errands.get(p.server);
                UUID me = Characters.id(p);
                Errand local = TownErrands.errand(p, giver).orElseThrow();
                if (local.to() != null || !local.ask().want().equals("grain")) return "missing ordinary giver offer";
                var proposed = new Errand(local.ask(), UUID.randomUUID(), UUID.randomUUID(), local.pay(), local.regard(),
                        local.penalty(), local.gift(), local.townRegard(), local.lead(), local.onDone(), local.onFailed());
                TownErrands.press(p, giver);
                TownErrands.take(p, giver);
                if (!book.promises(me).isEmpty()) return "legacy Take accepted an offer";

                var talk = CarryTalk.INSTANCE;
                String closed = takePage(p, giver, local);
                Talk.open(p, giver, Component.empty(), List.of());
                if (talk.answer(p, giver, closed).isPresent()) return "withdrawn page remained active";
                String changed = takePage(p, giver, proposed);
                Component refused = talk.answer(p, giver, changed).orElseThrow();
                if (!refused.getString().equals(CarryTransfer.Result.CLOSED.words().getString()) || !book.promises(me).isEmpty())
                    return "old shipment turned into the current local errand";
                var repriced = new Errand(local.ask(), local.from(), null, local.pay() + 1, local.regard(),
                        local.penalty(), local.gift(), local.townRegard(), local.lead(), local.onDone(), local.onFailed());
                talk.answer(p, giver, takePage(p, giver, repriced));
                if (!book.promises(me).isEmpty()) return "unchanged ask id hid a changed price";

                String stale = takePage(p, giver, proposed);
                String current = takePage(p, giver, local);
                if (stale.equals(current) || talk.answer(p, giver, stale).isPresent() || !book.promises(me).isEmpty())
                    return "displaced shipment took the next offer";
                if (talk.answer(p, giver, current).isEmpty()) return "a stale answer withdrew the new offer";
                var held = book.promises(me).get(local.ask().id());
                if (held == null || held.parcel() != null || !held.ask().equals(local.ask())
                        || talk.answer(p, giver, current).isPresent() || book.promises(me).size() != 1)
                    return "ordinary offer did not survive exactly once";
                return null;
            } finally {
                TownHopes.good = previous;
            }
        });
    }

    /** No other town fixture may lend us a second chest in this batch. */
    @GameTest(template = "empty", batch = "parcel_receipt")
    public static void authoriseExactlyFiveOfTwelve(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "herder");
        var speaker = shop.entity();
        ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(new BlockPos(1, 2, 3));
        for (int i = 1; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.STICK, 64));
        chest.setItem(0, new ItemStack(Items.WHEAT, 59));
        ServerPlayer p = MockPlayers.join(h, "parcel_carry");
        MockPlayers.check(h, List.of(p), () -> {
            p.moveTo(speaker.position());
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 12));
            var book = Errands.get(p.server);
            UUID me = Characters.id(p);
            shop.person().purse = 18;
            long start = Purse.balance(p);
            String id = promise(p, shop, "First", 12, 17);
            var original = book.promises(me).get(id);
            var quoted = CarryTransfer.preview(p, speaker, original).quote();
            if (quoted == null || quoted.units() != 5 || quoted.pay() != 17 || quoted.due() != 12
                    || p.getMainHandItem().getCount() != 12 || chest.getItem(0).getCount() != 59)
                return "wrong offer or simulation moved cargo";
            String stale = show(p, speaker);
            chest.setItem(0, new ItemStack(Items.WHEAT, 60));
            TownTopics.choose(p, speaker, stale);
            if (p.getMainHandItem().getCount() != 12 || book.progress(me, id) != 0)
                return "changed capacity accepted old terms";
            chest.setItem(0, new ItemStack(Items.WHEAT, 59));
            String partial = show(p, speaker);
            TownTopics.choose(p, speaker, partial);
            TownTopics.choose(p, speaker, partial);
            if (p.getMainHandItem().getCount() != 7 || chest.getItem(0).getCount() != 64 || book.progress(me, id) != 5
                    || shop.person().purse != 18 || Purse.balance(p) != start || book.promises(me).get(id).parcel().pay() != 17)
                return "partial receipt changed pay or lost part of the shipment";
            // An older chest already held 59 of these. A partial delivery must protect all 64.
            var counts = new net.minecraft.nbt.CompoundTag();
            shop.town().shelves.write(counts);
            var reloaded = new StoreCount();
            reloaded.read(counts);
            if (reloaded.required("grain", 64, 64) != 64) return "lost the opening stock";
            // The former generic button tried every promise. It may only refresh this menu.
            String other = promise(p, shop, "Second", 1, 1);
            chest.setItem(1, ItemStack.EMPTY);
            TownErrands.press(p, speaker);
            if (book.met(me, other) || book.met(me, id) || p.getMainHandItem().getCount() != 7)
                return "old screen delivered another load";
            if (CarryTransfer.handIn(p, speaker, original, quoted).stored() != 0) return "old promise replayed";
            String list = show(p, speaker);
            var answer = CarryTalk.INSTANCE.answer(p, speaker, list);
            var rows = CarryTalk.INSTANCE.follow(p, speaker, list).orElseThrow();
            if (answer.isEmpty() || rows.size() != 2) return "individual loads not selectable";
            Talk.open(p, speaker, answer.get(), rows);
            var finish = rows.stream().filter(row -> row.icons().size() == 1 && row.icons().get(0).getCount() == 7)
                    .findFirst().orElseThrow();
            TownTopics.choose(p, speaker, finish.id());
            TownTopics.choose(p, speaker, finish.id());
            if (!p.getMainHandItem().isEmpty() || chest.getItem(1).getCount() != 7 || !book.met(me, id)
                    || book.met(me, other) || !book.promised(me, other) || shop.person().purse != 1
                    || book.unpledged(shop.town().settlement.id, shop.person().id,
                            WorldCalendar.today(p.server), shop.person().purse) != 0 || Purse.balance(p) != start + 17)
                return "paid twice, moved another parcel or lost the physical remainder";
            return null;
        });
    }
}
