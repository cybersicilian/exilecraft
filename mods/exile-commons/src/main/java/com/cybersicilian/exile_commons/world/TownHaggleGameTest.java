package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.folk.Haggle;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.town.HaggleMemory;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.CounterTrade;
import com.cybersicilian.exile_core.shop.Haggling;
import com.cybersicilian.exile_core.shop.Shop;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Barter and haggling at a townsperson's counter (#2280): goods a town is short of buy more across the counter than
 * the same goods where there is plenty; the same trader gives more to a customer fluent in their tongue and practised
 * at Bartering; a deal applies for the visit up to the resale floor; a fixed-price people takes any ask as an offence,
 * remembers it, and forgives the regard it cost when its days are up.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownHaggleGameTest {
    private TownHaggleGameTest() {}

    private static int sells(MerchantOffers offers, Item goods) {
        for (int i = 0; i < offers.size(); i++) if (offers.get(i).getResult().is(goods)) return i;
        return -1;
    }

    private static String people(ServerLevel level, TownShopGameTest.Shop1 s) {
        return TownTongues.speakerTongue(level, s.town(), s.person()).map(Tongue::id).orElse("");
    }

    /**
     * Barter at the town's own valuation: the same grain is credit worth more on the counter while the town has none
     * than while it has plenty, and with an empty purse it pays for the butcher's meat. One town stands for both, at
     * two stock levels (a town's price is its stock against its target, whichever town it is).
     *
     * <p>A batch of its own, as the sold-out shop's (#2917): pricing a sale first brings the books up to what the
     * town's stores hold ({@code TownStock.refresh}, which only ever raises them), and a town's ground reaches over
     * every other test's plot, so "none" on the books became whatever grain the other shop tests had sold into their
     * chests, and the town short of grain paid the same as the town with plenty. The test takes the grain out of every
     * store on its ground first, which only a test running alone may do.
     */
    @GameTest(template = "empty", batch = "town_haggle_short")
    public static void goodsATownIsShortOfBuyMoreAcrossTheCounter(GameTestHelper helper) {
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, "butcher");
        Item grain = TownShop.goods("grain").orElseThrow(), meat = TownShop.goods("meat").orElseThrow();
        Commodity c = DailyTick.goods.get("grain").orElseThrow();
        double target = s.town().settlement.target(c);
        ServerPlayer p = TownShopGameTest.customer(helper, 0);
        ItemStack lot = new ItemStack(grain, 16);
        try {
            ServerLevel level = helper.getLevel();
            while (TownStock.take(level, s.town(), "grain", 64, false) > 0) {
                // a stack at a time, till the town's ground holds no grain
            }
            s.market().setStock("grain", Math.max(64, target * 4));
            s.entity().setTradingPlayer(p);
            p.containerMenu = new MerchantMenu(1, p.getInventory(), s.entity());
            long plenty = ShopValues.quote(p, (MerchantMenu) p.containerMenu, lot).map(ShopValues.Quote::copper).orElse(0L);
            double plentyStock = s.market().stock("grain");
            s.entity().setTradingPlayer(null);

            s.market().setStock("grain", 0);
            s.entity().setTradingPlayer(p);
            MerchantMenu m = new MerchantMenu(2, p.getInventory(), s.entity());
            p.containerMenu = m;
            long shortOf = ShopValues.quote(p, m, lot).map(ShopValues.Quote::copper).orElse(0L);
            if (plenty <= 0 || shortOf <= plenty) {
                boolean here = SettlementData.get(level.getServer()).townAt(level, p.blockPosition()).filter(t -> t == s.town()).isPresent();
                helper.fail("Grain should buy more where the town has none: " + shortOf + "c short, " + plenty + "c with plenty"
                        + " (books: " + plentyStock + " with plenty, " + s.market().stock("grain") + " when short, after the stores were counted;"
                        + " target " + target + ", base value " + c.baseValue() + "c, price level " + com.cybersicilian.exile_commons.economy.Market.priceLevel()
                        + ", treasury " + s.market().treasury() + "c; the customer stands in this town: " + here
                        + ", the town is big enough to want grain: " + (c.minTier().ordinal() <= s.town().settlement.tier.ordinal())
                        + ", its stores have room for " + (lot.getCount() - TownStock.put(level, s.town(), lot, true).getCount())
                        + " of the " + lot.getCount() + ")");
                return;
            }
            int index = sells(m.getOffers(), meat);
            if (index < 0) {
                helper.fail("The butcher should sell meat");
                return;
            }
            long price = ShopPrice.coins(m.getOffers().get(index));
            int need = (int) Math.min(64, 2 * Math.max(1, (price * 16 + shortOf - 1) / shortOf) + 4);   // prices fall as it sells
            p.getInventory().setItem(0, new ItemStack(grain, need));
            CounterTrade.move(p, m, 3 + 27);   // hotbar slot 0 onto the counter
            if (Shop.trade(p, index, false) != 1 || p.getInventory().countItem(meat) == 0) {
                helper.fail("Grain on the counter and an empty purse should buy the meat (" + need + " grain against " + price + "c)");
                return;
            }
            helper.succeed();
        } finally {
            s.entity().setTradingPlayer(null);
        }
    }

    /**
     * The same trader, the same ask: taken from a customer fluent in their tongue with Bartering 50, not from one
     * who gets by in broken common with no skill. Then at the counter, the customer the trader likes best gets what
     * the trader gives, and the price drops for the visit without crossing the resale floor.
     */
    @GameTest(template = "empty")
    public static void aHaggleGoesBetterInTheirTongueAndWithBartering(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, "butcher");
        Item meat = TownShop.goods("meat").orElseThrow();
        String people = people(level, s);
        TownHaggle.pin(people, Haggle.Custom.OPEN);
        ServerPlayer p = TownShopGameTest.customer(helper, 100_000);
        try {
            Haggle.Temper temper = Haggle.temper(s.person().id);
            int mood = (int) Math.round(s.person().needs.mood());
            Haggle.Buyer fluent = new Haggle.Buyer(0, Haggle.SKILL_FULL, 1.0, true, true, false, false);
            Haggle.Buyer broken = new Haggle.Buyer(0, 0, 0.2, false, true, false, false);
            int ask = Haggle.gives(temper, Haggle.Custom.OPEN, mood, fluent);
            if (ask < 1 || ask <= Haggle.gives(temper, Haggle.Custom.OPEN, mood, broken)) {
                helper.fail("A " + temper + " trader should give a fluent, practised customer more: " + ask);
                return;
            }
            Haggle.Reply good = TownHaggle.answer(s.town(), s.person(), UUID.randomUUID(), Haggle.Custom.OPEN, fluent, ask);
            Haggle.Reply poor = TownHaggle.answer(s.town(), s.person(), UUID.randomUUID(), Haggle.Custom.OPEN, broken, ask);
            if (good.answer() != Haggle.Answer.TAKEN || poor.answer() == Haggle.Answer.TAKEN) {
                helper.fail(ask + "% off: the fluent barterer got " + good.answer() + ", the other " + poor.answer());
                return;
            }

            s.person().relationships.put(Characters.id(p), 100);
            s.entity().setTradingPlayer(p);
            MerchantMenu m = new MerchantMenu(1, p.getInventory(), s.entity());
            p.containerMenu = m;
            int index = sells(m.getOffers(), meat);
            if (index < 0) {
                helper.fail("The butcher must offer meat before bargaining");
                return;
            }
            MerchantOffer listed = m.getOffers().get(index);
            long before = ShopPrice.coins(listed);
            TownShop.Stall stall = s.entity().stall();
            if (stall == null || !stall.lots().containsKey(listed)) {
                helper.fail("No listed lot for the meat");
                return;
            }
            // Save the original cost and limit. The agreement replaces this lot on the stall.
            ShopLots.Lot lot = stall.lots().get(listed);
            int gives = Haggle.gives(temper, Haggle.Custom.OPEN, mood, TownHaggle.buyer(p, m, s.town(), s.person()));
            Optional<Haggle.Reply> reply = Haggling.ask(p, m, index, Math.max(1, gives));
            if (reply.isEmpty()) {
                helper.fail("A townsperson's sale should be open to a haggle");
                return;
            }
            if (gives >= 1) {
                MerchantOffer now = m.getOffers().get(index);
                long after = ShopPrice.coins(now);
                int[] terms = Haggling.terms(p, m).orElse(new int[0]);
                long expected = ShopLots.charge(ShopLots.off(before, gives), lot.limit(), true);
                if (reply.get().answer() != Haggle.Answer.TAKEN || reply.get().percent() != gives
                        || before != lot.copper() || after != expected || after < lot.limit() || after > before
                        || terms[index] != gives || !stall.lots().containsKey(now) || stall.lots().get(now).copper() != after) {
                    helper.fail(gives + "% off " + before + "c should be taken and stand on the offer: " + reply.get().answer()
                            + ", now " + after + "c, terms " + terms[index]);
                    return;
                }
                if (Haggling.ask(p, m, index, 1).isPresent()) {
                    helper.fail("An offer with a deal on it is not haggled again");
                    return;
                }
                long purse = Purse.balance(p);
                if (Shop.trade(p, index, false) != 1 || purse - Purse.balance(p) != after) {
                    helper.fail("The meat should sell at the agreed " + after + "c, paid " + (purse - Purse.balance(p)));
                    return;
                }
            } else {
                helper.fail("The buyer must negotiate a positive discount to exercise payment");
                return;
            }
            helper.succeed();
        } finally {
            s.entity().setTradingPlayer(null);
            TownHaggle.pin(people, null);
        }
    }

    /**
     * A fixed-price people: any ask is an offence that costs regard; the trader remembers the ask and will not talk
     * prices again that week; the regard comes back when the offence's days are up.
     */
    @GameTest(template = "empty")
    public static void aFixedPricePeopleRefusesToHaggleAndRemembersTheAsk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, "butcher");
        Item meat = TownShop.goods("meat").orElseThrow();
        String people = people(level, s);
        TownHaggle.pin(people, Haggle.Custom.FIXED_PRICE);
        ServerPlayer p = TownShopGameTest.customer(helper, 100_000);
        UUID who = Characters.id(p);
        try {
            if (TownHaggle.custom(level, s.town(), s.person()) != Haggle.Custom.FIXED_PRICE) {
                helper.fail("The pinned custom should be the people's");
                return;
            }
            s.person().relationships.put(who, 40);
            long day = s.town().settlement.day;
            s.entity().setTradingPlayer(p);
            MerchantMenu m = new MerchantMenu(1, p.getInventory(), s.entity());
            p.containerMenu = m;
            int index = sells(m.getOffers(), meat);
            long before = ShopPrice.coins(m.getOffers().get(index));
            Optional<Haggle.Reply> first = Haggling.ask(p, m, index, 5);
            HaggleMemory mem = s.person().haggles.get(who);
            if (first.isEmpty() || first.get().answer() != Haggle.Answer.OFFENDED
                    || s.person().relationship(who) != 40 - Haggle.OFFENCE_GOODWILL) {
                helper.fail("An ask among a fixed-price people should offend and cost regard: " + first + ", regard "
                        + s.person().relationship(who));
                return;
            }
            if (mem == null || mem.fixedAsk != 5 || mem.fixedUntil != day + Haggle.FIXED_REMEMBERED_DAYS) {
                helper.fail("The trader should remember the ask for a week");
                return;
            }
            Optional<Haggle.Reply> second = Haggling.ask(p, m, index, 1);
            if (second.isEmpty() || second.get().answer() != Haggle.Answer.REFUSED
                    || s.person().relationship(who) != 40 - Haggle.OFFENCE_GOODWILL
                    || ShopPrice.coins(m.getOffers().get(index)) != before) {
                helper.fail("While it is remembered there is no talk of prices, and nothing more is lost: " + second);
                return;
            }
            s.town().settlement.day = day + Haggle.FIXED_REMEMBERED_DAYS;
            TownHaggle.dawn(s.town());
            if (s.person().relationship(who) != 40) {
                helper.fail("The regard an offence cost should come back: " + s.person().relationship(who));
                return;
            }
            Optional<Haggle.Reply> later = Haggling.ask(p, m, index, 5);
            if (later.isEmpty() || later.get().answer() != Haggle.Answer.OFFENDED) {
                helper.fail("A week on, the price is still the price: " + later);
                return;
            }
            s.town().settlement.day = day;
            helper.succeed();
        } finally {
            s.entity().setTradingPlayer(null);
            TownHaggle.pin(people, null);
        }
    }
}
