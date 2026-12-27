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
