package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.purse.Purse;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The shop's one-click trades on vanilla's menu: a click trades once, a shift-click trades until the goods or the
 * stock run out, a trade that can't be paid takes nothing, and the hidden payment slots are always left empty. The
 * counter: goods on it sell into the purse, come back on Return, and a buy sells the counter first, handing back
 * any goods the offer itself asks for. Barters only: coins come from Exile Commons, which Core's test server
 * doesn't load, so a test buyer stands in for its market (diamonds at {@link #DIAMOND} copper each).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ShopGameTest {
    private static final BlockPos TRADER = new BlockPos(1, 2, 1);
    private static final GameProfile BUYER =
            new GameProfile(UUID.fromString("5b0b0000-0000-4000-8000-00000000500b"), "shop_test");

    private static final long DIAMOND = 50;
    private static volatile boolean buyerRegistered;

    /** Marks the test's stand-in forgeries, which the purse refuses. */
    private static final String FORGED = "exile_core_test_forged";

    static {
        Purse.refuse(s -> s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FORGED));
    }

    private ShopGameTest() {}

    @GameTest(template = "empty")
    public static void shopGridTracksMutableCostsAndInventory(GameTestHelper h) {
        var offer = offer(Items.WHEAT, 4, Items.BREAD, 2);
        var inv = open(h, offer).getInventory();
        var wheat = new ItemStack(Items.WHEAT, 4);
        inv.setItem(0, wheat);
        var prices = new Affordability();
        prices.refresh(inv, 0, 1);
        h.assertTrue(prices.test(offer), "valid barter hidden");
        wheat.shrink(1);
        prices.refresh(inv, 0, 1);
        h.assertFalse(prices.test(offer), "stale inventory count");
        offer.setSpecialPriceDiff(-1);
        h.assertTrue(prices.test(offer), "discount ignored");
        offer.setToOutOfStock();
        h.assertFalse(prices.test(offer), "sold out");
        h.assertFalse(prices.test(offer(Items.WHEAT, 5, Items.BREAD, 2)), "stale replacement offer");
        h.succeed();
    }

    /** Stands in for Commons' market: buys diamonds, and only diamonds, as a market good. */
    private static void registerBuyer() {
        if (buyerRegistered) return;
        buyerRegistered = true;
        ShopValues.register(new ShopValues.Buyer() {
            @Override
            public Optional<ShopValues.Quote> quote(ServerPlayer player, ItemStack stack) {
                return stack.is(Items.DIAMOND) ? Optional.of(new ShopValues.Quote(DIAMOND * stack.getCount(), true)) : Optional.empty();
            }

            @Override
            public long sell(ServerPlayer player, ItemStack stack) {
                if (!stack.is(Items.DIAMOND)) return 0;
                long paid = DIAMOND * stack.getCount();
                stack.setCount(0);
                return paid;
            }
        });
    }

    /** A still trader with these offers and a buyer standing next to it with the trade window open. */
    private static ServerPlayer open(GameTestHelper helper, MerchantOffer... offers) {
        WanderingTrader trader = helper.spawn(EntityType.WANDERING_TRADER, TRADER);
        trader.setNoAi(true);
        trader.getOffers().clear(); // a server-side trader ignores overrideOffers and rolls its own
        for (MerchantOffer o : offers) trader.getOffers().add(o);
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), BUYER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setData(Purse.COPPER, 0L);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(TRADER.east(1)));
        p.moveTo(at.x, at.y, at.z);
        trader.setTradingPlayer(p);
        p.containerMenu = new MerchantMenu(1, p.getInventory(), trader);
        return p;
    }

    private static MerchantOffer offer(Item pay, int count, Item get, int maxUses) {
        return new MerchantOffer(new ItemCost(pay, count), Optional.empty(), new ItemStack(get), maxUses, 1, 0F);
    }

    private static int count(ServerPlayer p, Item item) {
        return p.getInventory().countItem(item);
    }

    private static void assertPaymentEmpty(GameTestHelper helper, ServerPlayer p) {
        MerchantMenu m = (MerchantMenu) p.containerMenu;
        for (int i = Shop.PAY_A; i <= Shop.RESULT; i++) {
            if (m.getSlot(i).hasItem()) helper.fail("Trade slot " + i + " kept " + m.getSlot(i).getItem());
        }
    }

    @GameTest(template = "empty")
    public static void aClickTradesOnce(GameTestHelper helper) {
        ServerPlayer p = open(helper, offer(Items.WHEAT, 4, Items.BREAD, 8));
        p.getInventory().add(new ItemStack(Items.WHEAT, 10));
        int made = Shop.trade(p, 0, false);
        if (made != 1 || count(p, Items.BREAD) != 1 || count(p, Items.WHEAT) != 6) {
            helper.fail("One click made " + made + " trades: " + count(p, Items.BREAD) + " bread, " + count(p, Items.WHEAT) + " wheat");
        }
        if (((MerchantMenu) p.containerMenu).getOffers().get(0).getUses() != 1) helper.fail("The offer wasn't used once");
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aShiftClickTradesUntilTheGoodsRunOut(GameTestHelper helper) {
        ServerPlayer p = open(helper, offer(Items.WHEAT, 4, Items.BREAD, 8));
        p.getInventory().add(new ItemStack(Items.WHEAT, 10));
        int made = Shop.trade(p, 0, true);
        if (made != 2 || count(p, Items.BREAD) != 2 || count(p, Items.WHEAT) != 2) {
            helper.fail("A shift-click with 10 wheat made " + made + " trades, leaving " + count(p, Items.WHEAT) + " wheat");
        }
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aShiftClickStopsAtTheStock(GameTestHelper helper) {
        ServerPlayer p = open(helper, offer(Items.WHEAT, 4, Items.BREAD, 3));
        p.getInventory().add(new ItemStack(Items.WHEAT, 64));
        int made = Shop.trade(p, 0, true);
        MerchantOffer o = ((MerchantMenu) p.containerMenu).getOffers().get(0);
        if (made != 3 || !o.isOutOfStock() || count(p, Items.WHEAT) != 52) {
            helper.fail("Stock 3 allowed " + made + " trades (out of stock: " + o.isOutOfStock() + ")");
        }
        if (Shop.trade(p, 0, false) != 0) helper.fail("A sold-out offer still traded");
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aTradeThatCantBePaidTakesNothing(GameTestHelper helper) {
        MerchantOffer book = new MerchantOffer(new ItemCost(Items.PAPER, 3), Optional.of(new ItemCost(Items.LEATHER, 1)),
                new ItemStack(Items.BOOK), 4, 1, 0F);
        ServerPlayer p = open(helper, book);
        p.getInventory().add(new ItemStack(Items.PAPER, 5));
        if (Shop.trade(p, 0, true) != 0 || count(p, Items.PAPER) != 5 || count(p, Items.BOOK) != 0) {
            helper.fail("Paper without leather bought a book or lost paper: " + count(p, Items.PAPER) + " paper left");
        }
        assertPaymentEmpty(helper, p);
        p.getInventory().add(new ItemStack(Items.LEATHER, 1));
        if (Shop.trade(p, 0, false) != 1 || count(p, Items.BOOK) != 1 || count(p, Items.PAPER) != 2) {
            helper.fail("Paper and leather didn't make one book");
        }
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    private static Container counter(ServerPlayer p) {
        return ShopCounter.of((MerchantMenu) p.containerMenu);
    }

    private static int onCounter(ServerPlayer p, Item item) {
        return counter(p).countItem(item);
    }

    @GameTest(template = "empty")
    public static void theCounterSellsWhatTheMerchantBuysAndKeepsTheRest(GameTestHelper helper) {
        registerBuyer();
        ServerPlayer p = open(helper, offer(Items.WHEAT, 4, Items.BREAD, 8));
        MerchantMenu m = (MerchantMenu) p.containerMenu;
        p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        p.getInventory().add(new ItemStack(Items.DIRT, 5));
        for (int slot = CounterTrade.FIRST_QUOTED; slot < ShopCounter.FIRST; slot++) {
            if (m.getSlot(slot).hasItem()) CounterTrade.move(p, m, slot);
        }
        if (onCounter(p, Items.DIAMOND) != 3 || onCounter(p, Items.DIRT) != 5 || count(p, Items.DIAMOND) != 0) {
            helper.fail("Shift-click didn't move both stacks onto the counter");
        }
        long paid = CounterTrade.settle(p, m, true);
        if (paid != 3 * DIAMOND || Purse.balance(p) != 3 * DIAMOND) helper.fail("Selling 3 diamonds paid " + paid);
        if (onCounter(p, Items.DIAMOND) != 0 || onCounter(p, Items.DIRT) != 5) helper.fail("The counter kept diamonds or lost dirt");
        CounterTrade.settle(p, m, false);
        if (onCounter(p, Items.DIRT) != 0 || count(p, Items.DIRT) != 5) helper.fail("Return didn't give the dirt back");
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBuySellsTheCounterAndHandsBackWhatTheOfferTakes(GameTestHelper helper) {
        registerBuyer();
        ServerPlayer p = open(helper, offer(Items.WHEAT, 4, Items.BREAD, 8));
        MerchantMenu m = (MerchantMenu) p.containerMenu;
        counter(p).setItem(0, new ItemStack(Items.WHEAT, 4));
        counter(p).setItem(1, new ItemStack(Items.DIAMOND, 2));
        counter(p).setItem(2, new ItemStack(Items.DIRT, 1));
        if (Shop.trade(p, 0, false) != 1 || count(p, Items.BREAD) != 1) helper.fail("Wheat on the counter didn't pay for bread");
        if (count(p, Items.WHEAT) != 0 || onCounter(p, Items.WHEAT) != 0) helper.fail("The wheat wasn't spent");
        if (Purse.balance(p) != 2 * DIAMOND || onCounter(p, Items.DIAMOND) != 0) helper.fail("The diamonds weren't sold in the deal");
        if (onCounter(p, Items.DIRT) != 1) helper.fail("Dirt nobody buys left the counter");
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBuyThatCantBeMadeSellsNothing(GameTestHelper helper) {
        registerBuyer();
        ServerPlayer p = open(helper, offer(Items.WHEAT, 4, Items.BREAD, 8));
        counter(p).setItem(0, new ItemStack(Items.DIAMOND, 2));
        if (Shop.trade(p, 0, false) != 0) helper.fail("Bread was bought without wheat");
        if (onCounter(p, Items.DIAMOND) != 2 || Purse.balance(p) != 0) helper.fail("A failed buy still sold the counter");
        assertPaymentEmpty(helper, p);
        helper.succeed();
    }

    /** A stack the purse refuses (a forged coin) pays no trader, though the price ignores components (#506). */
    @GameTest(template = "empty")
    public static void aRefusedCoinPaysNoTrader(GameTestHelper helper) {
        MerchantOffer bread = offer(Items.GOLD_NUGGET, 4, Items.BREAD, 8);
        ServerPlayer p = open(helper, bread);
        MerchantMenu m = (MerchantMenu) p.containerMenu;
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(FORGED, true);
        ItemStack forged = new ItemStack(Items.GOLD_NUGGET, 4);
        forged.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        m.getSlot(Shop.PAY_A).set(forged.copy());
        boolean forgedPays = m.getSlot(Shop.RESULT).hasItem();
        m.getSlot(Shop.PAY_A).set(new ItemStack(Items.GOLD_NUGGET, 4));
        boolean realPays = m.getSlot(Shop.RESULT).hasItem();
        m.getSlot(Shop.PAY_A).set(ItemStack.EMPTY);
        p.getInventory().add(forged.copy());
        int counted = ShopPrice.have(p.getInventory(), bread.getItemCostA());
        if (forgedPays) helper.fail("Forged nuggets in the payment slot completed the trade");
        else if (!realPays) helper.fail("Real nuggets in the payment slot did not complete the trade");
        else if (counted != 0) helper.fail("The shop counts " + counted + " forged nuggets toward the price");
        else if (Purse.value(forged) != 0) helper.fail("The purse values a refused stack");
        else helper.succeed();
    }

    /** Pickpocketing's "lifted items sell" (#1447): at 99 a fence's price for marked goods is a fifth higher. */
    @GameTest(template = "empty")
    public static void liftedGoodsFetchMoreAtTheFence(GameTestHelper helper) {
        ServerPlayer thief = com.cybersicilian.exile_core.api.MockPlayers.join(helper, "lifted_sell");
        try {
            long novice = ShopValues.lifted(thief, 100);
            com.cybersicilian.exile.rules.Skill pick = com.cybersicilian.exile.rules.Skill.byId("pickpocketing").orElseThrow();
            com.cybersicilian.exile_core.data.ExileXp.of(thief).progress().addXp(pick, com.cybersicilian.exile.rules.XpCurve.xpForLevel(99));
            long master = ShopValues.lifted(thief, 100);
            if (master <= novice) {
                helper.fail("a fence pays " + novice + " at level 1 and " + master + " at 99 for 100 copper of lifted goods");
                return;
            }
            helper.succeed();
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(thief);
        }
    }
}
