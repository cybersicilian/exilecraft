package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Sicknesses;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Shop;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Townspeople keep shop (TownShop): a herder sells meat from the town's stock and buys grain with its treasury, at
 * the market's prices in coins; each trade moves the market by exactly what changed hands; a hostile customer finds
 * the shop sold out; a happy herder charges less than a miserable one (#1801); the jobless and guards keep none. Fuzs' Trading Post in a Market Hall is tested in Exile
 * Compat ({@code TradingPostGameTest}).
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownShopGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    /** The town's storage: a chest beside the shopkeeper (a town's stock is what its storage holds, #1002). */
    private static final BlockPos STORE = new BlockPos(1, 2, 3);
    private static final GameProfile CUSTOMER =
            new GameProfile(UUID.fromString("7c0d0000-0000-4000-8000-00000000500c"), "town_shop_test");
    private static final GameProfile GRIMY =
            new GameProfile(UUID.fromString("7c0d0000-0000-4000-8000-00000000500d"), "town_shop_grimy");
    private static final long TREASURY = 5_000;

    private TownShopGameTest() {}

    /**
     * A town with a herder in it, 40 meat and no grain in its storage (a chest at {@code STORE}, with room to
     * spare), and the herder standing at {@code AT}. Tests run side by side and a town's ground is wide, so a
     * town's stock may count a neighbour's chest too: assertions compare stock before and after.
     */
    public record Shop1(SettlementData.Town town, Townsperson person, TownspersonEntity entity) {
        public Market market() { return town.settlement.market; }
    }

    /** Also the fixture of other mods' shop tests (Exile Tinkers' toolsmith). */
    public static Shop1 shop(GameTestHelper helper, String profession) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(AT), "Shop Test");
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = profession;
        town.settlement.people.add(person);
        Market market = town.settlement.market;
        market.addTreasury(TREASURY - market.treasury());
        helper.setBlock(STORE, Blocks.CHEST);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        e.setUUID(person.id);
        e.setOutfit(profession);
        Vec3 p = Vec3.atBottomCenterOf(helper.absolutePos(AT));
        e.moveTo(p.x, p.y, p.z, 0F, 0F);
        e.setNoAi(true);
        level.addFreshEntity(e);
        Shop1 shop = new Shop1(town, person, e);
        stock(helper, "meat", 40);
        return shop;
    }

    /** Puts {@code count} of a commodity's goods (made whole, as a shop sells them) in the fixture's chest. */
    public static void stock(GameTestHelper helper, String commodity, int count) {
        Item item = goods(commodity);
        ChestBlockEntity chest = (ChestBlockEntity) helper.getBlockEntity(STORE);
        for (int slot = 0; count > 0 && slot < chest.getContainerSize(); slot++) {
            if (!chest.getItem(slot).isEmpty()) continue;
            int n = Math.min(count, item.getDefaultMaxStackSize());
            chest.setItem(slot, com.cybersicilian.exile_core.gear.Wares.make(item, n));
            count -= n;
        }
    }

    public static ServerPlayer customer(GameTestHelper helper, long purse) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), CUSTOMER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setData(Purse.COPPER, purse);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(AT.east(2)));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static int find(MerchantOffers offers, Item result, Item cost) {
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer o = offers.get(i);
            if (result != null && o.getResult().is(result)) return i;
            if (cost != null && o.getCostA().is(cost)) return i;
        }
        return -1;
    }

    private static Item goods(String commodity) {
        return TownShop.goods(commodity).orElseThrow(() -> new IllegalStateException("no item for " + commodity));
    }

    /**
     * A batch of its own (#2917): a town's ground is wide, so its stock counted the meat in other tests' chests; the
     * test empties every chest on its ground of meat, which only a test running alone may do.
     */
    @GameTest(template = "empty", batch = "town_shop_sold_out")
    public static void aShopkeeperKeepsTheirShopWhileItIsSoldOut(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        helper.setBlock(STORE, Blocks.AIR);
        while (TownStock.take(helper.getLevel(), s.town(), "meat", 64, false) > 0) {
            // a stack at a time, till the town's ground holds no meat
        }
        s.market().setStock("meat", 0);   // none on the books either: the stores only ever raise it (2026-12-11)
        s.market().addTreasury(-s.market().treasury());
        if (!s.entity().getOffers().isEmpty()) helper.fail("No stock and no coin should leave nothing to trade");
        if (!TownShop.keeps(helper.getLevel(), s.person().id)) helper.fail("A sold-out butcher still keeps a shop");
        // Even if the stall has no offers, the local counter can still take market goods.
        s.person().profession = null;
        for (String good : java.util.List.copyOf(s.market().stockView().keySet())) s.market().setStock(good, 0);
        if (!TownShop.keeps(helper.getLevel(), s.person().id)) helper.fail("A bare town still has a selling counter");
        s.person().grownOn = s.town().settlement.day + 1;
        if (TownShop.keeps(helper.getLevel(), s.person().id)) helper.fail("A child cannot take over the counter");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "town_shop_bare")
    public static void theLocalCounterCanSellGoodsWithNoOffersOrTreasury(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        helper.setBlock(STORE, Blocks.AIR);
        s.person().profession = null;
        s.market().addTreasury(-s.market().treasury());
        ServerPlayer player = customer(helper, 0);
        s.entity().setTradingPlayer(player);
        try {
            MerchantMenu menu = new MerchantMenu(1, player.getInventory(), s.entity());
            player.containerMenu = menu;
            helper.assertTrue(menu.getOffers().isEmpty(), "A fresh bare counter has no sale or bid lots");
            com.cybersicilian.exile_core.shop.ShopCounter.of(menu).setItem(0, new ItemStack(goods("grain"), 3));
            long paid = com.cybersicilian.exile_core.shop.CounterTrade.settle(player, menu, true);
            helper.assertTrue(paid > 0 && Purse.balance(player) == paid, "The ordinary counter pays for market goods");
            helper.assertTrue(com.cybersicilian.exile_core.shop.ShopCounter.of(menu).isEmpty(), "The grain was taken");
            helper.assertTrue(s.market().treasury() == 0, "An empty treasury never pays out");
        } finally {
            s.entity().setTradingPlayer(null);
            player.containerMenu = player.inventoryMenu;
        }
        helper.succeed();
    }

    /**
     * #2280 part 1 (#3456): someone with no trade hawks a small lot of what the town has to spare, one lot a visit;
     * a child keeps no basket. A batch of its own, since it counts on the town's meat.
     */
    @GameTest(template = "empty", batch = "town_shop_basket")
    public static void theJoblessSellFromABasket(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        s.person().profession = null;
        Item meat = goods("meat");
        MerchantOffers offers = TownShop.open(helper.getLevel(), s.person().id).offers();
        int at = find(offers, meat, null);
        if (at < 0) helper.fail("A jobless townsperson in a town with meat to spare should hawk some");
        MerchantOffer o = offers.get(at);
        if (o.getResult().getCount() > TownShop.BASKET_UNITS) helper.fail("A basket holds a small lot, not " + o.getResult().getCount());
        if (o.getMaxUses() != 1) helper.fail("A basket holds one lot of a good, not " + o.getMaxUses());
        if (!TownShop.keeps(helper.getLevel(), s.person().id)) helper.fail("One with a basket keeps a shop");
        if (offers.size() > TownShop.BASKET_KINDS + 1) {
            helper.fail("A basket sells " + TownShop.BASKET_KINDS + " kinds and asks for one, not " + offers.size() + " things");
        }
        s.person().grownOn = s.town().settlement.day + 1;
        if (!TownShop.open(helper.getLevel(), s.person().id).offers().isEmpty()) helper.fail("A child keeps no basket");
        helper.succeed();
    }

    /**
     * The town's books are its stock (2026-12-11, "NPCs never have shops with stock"): with no meat in any stockpile,
     * a butcher still sells the meat the ledger holds, and pricing the shop against empty stores never lowers it.
     * Same batch as the sold-out test, since it empties the town's ground of meat.
     */
    @GameTest(template = "empty", batch = "town_shop_sold_out")
    public static void aShopSellsWhatIsOnTheBooksWithNothingInTheStores(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        helper.setBlock(STORE, Blocks.AIR);
        while (TownStock.take(helper.getLevel(), s.town(), "meat", 64, false) > 0) {
            // a stack at a time, till the town's ground holds no meat
        }
        s.market().setStock("meat", 40);
        TownStock.refresh(helper.getLevel(), s.town());
        if (s.market().stock("meat") != 40) {
            helper.fail("Empty stores lowered the town's meat to " + s.market().stock("meat"));
            return;
        }
        Item meat = goods("meat");
        boolean sells = s.entity().getOffers().stream().anyMatch(o -> !o.isOutOfStock() && o.getResult().is(meat));
        if (!sells) helper.fail("A butcher with meat on the books and none in the stores should still sell it");
        else helper.succeed();
    }

    @GameTest(template = "empty", batch = "town_shop_news")
    public static void marketNewsReadsTheSameLotsWithoutOpeningShops(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        ServerPlayer p = customer(helper, 0);
        while (TownStock.take(helper.getLevel(), s.town(), "grain", 64, false) > 0) {
            // Clear any neighbouring test stores before comparing the live window.
        }
        s.market().setStock("grain", 0);
        s.market().setStock("meat", 40);
        s.town().waresDay = s.town().settlement.day - 1;
        s.town().waresSold.put("yesterday", 1);
        TownStock.refresh(helper.getLevel(), s.town());
        double before = s.market().stock("meat");
        var news = MarketNews.prices(p, s.town());
        var prices = news.items();
        var sample = new ItemStack(goods("meat"));
        var meat = DailyTick.goods.get("meat").orElseThrow();
        var cargo = news.cargo(s.town(), sample, false, meat, 1, 64, 10000, false);
        if (s.market().stock("meat") != before || s.market().treasury() != TREASURY
                || !s.town().waresSold.containsKey("yesterday")) {
            helper.fail("a remote read changed stock, treasury or daily counters");
            return;
        }
        var window = TownShop.open(helper.getLevel(), s.person().id, p);
        for (var lot : window.lots().values()) {
            var book = prices.get(goods(lot.commodity()));
            boolean buy = lot.side() == com.cybersicilian.exile_commons.economy.ShopLots.Side.SELLS;
            var quote = book == null ? null : buy ? book.buy() : book.sell();
            if (quote == null || quote.price() != lot.copper() || quote.units() != lot.units() || quote.lots() != lot.uses()) {
                helper.fail("card and shop disagree for " + lot.commodity());
                return;
            }
            if (buy) {
                var fill = cargo.stream().filter(line -> line.venue() == MarketNews.Venue.SHOP_BUY)
                        .findFirst().orElseThrow().fill().quote();
                int lots = Math.min(64 / lot.units(), lot.uses());
                helper.assertTrue(fill.units() == lots * lot.units() && fill.coins() == lots * lot.copper(),
                        "the quoted cargo must match an entire shop batch");
            }
        }
        if (window.lots().size() != 2) helper.fail("expected the herder's two sides");
        else helper.succeed();
    }

    /** A batch of its own: grain in other tests' chests on the town's ground filled its want, so the herder bought none (#2917). */
    @GameTest(template = "empty", batch = "town_shop_herder")
    public static void aHerderSellsMeatAndBuysGrainAtTheMarketsPrices(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        while (TownStock.take(helper.getLevel(), s.town(), "grain", 64, false) > 0) {
            // a stack at a time, till the town's ground holds no grain
        }
        s.market().setStock("grain", 0);
        Item meat = goods("meat"), grain = goods("grain");
        ServerPlayer p = customer(helper, 10_000);
        MerchantOffers offers = s.entity().getOffers();
        int sells = find(offers, meat, null), buys = find(offers, null, grain);
        if (offers.size() != 2 || sells < 0 || buys < 0) {
            helper.fail("A herder should sell meat and buy grain, offered " + offers.size() + ": " + s.market().stockView());
            return;
        }
        s.entity().setTradingPlayer(p);
        p.containerMenu = new MerchantMenu(1, p.getInventory(), s.entity());

        int meatUnits = offers.get(sells).getResult().getCount();
        double meatBefore = s.market().stock("meat"), grainBefore = s.market().stock("grain");
        int chestMeat = countIn(helper, meat);
        long purse = Purse.balance(p);
        if (Shop.trade(p, sells, false) != 1) {
            helper.fail("Buying meat from the herder didn't go through");
            return;
        }
        long paid = purse - Purse.balance(p);
        if (p.getInventory().countItem(meat) != meatUnits || s.market().stock("meat") != meatBefore - meatUnits
                || s.market().treasury() != TREASURY + paid || paid <= 0) {
            helper.fail("Buying " + meatUnits + " meat for " + paid + "c left stock " + s.market().stock("meat")
                    + " and treasury " + s.market().treasury());
            return;
        }

        int grainUnits = offers.get(buys).getCostA().getCount();
        p.getInventory().add(new ItemStack(grain, grainUnits));
        long before = Purse.balance(p) + coinsIn(p);
        if (Shop.trade(p, buys, false) != 1) {
            helper.fail("Selling grain to the herder didn't go through");
            return;
        }
        long got = Purse.balance(p) + coinsIn(p) - before;
        if (s.market().stock("grain") != grainBefore + grainUnits || s.market().treasury() != TREASURY + paid - got || got <= 0) {
            helper.fail("Selling " + grainUnits + " grain for " + got + "c left stock " + s.market().stock("grain")
                    + " and treasury " + s.market().treasury());
            return;
        }
        TownStock.refresh(helper.getLevel(), s.town());
        if (s.market().stock("meat") != meatBefore - meatUnits || s.market().stock("grain") != grainBefore + grainUnits)
            helper.fail("The goods didn't move in the town's storage: meat " + s.market().stock("meat") + ", grain "
                    + s.market().stock("grain") + " (chest had " + chestMeat + " meat, now " + countIn(helper, meat) + ")");
        else if (s.person().relationship(p.getUUID()) <= 0) helper.fail("Trading didn't count with the herder");
        else helper.succeed();
        s.entity().setTradingPlayer(null);
    }

    /**
     * A hostile regard shuts the shop to them (#2508): the offers already handed out empty, or every one sells out
     * (#2917: they once had to be sold out, never empty).
     */
    @GameTest(template = "empty")
    public static void aHostileCustomerFindsTheShopSoldOut(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        ServerPlayer p = customer(helper, 10_000);
        MerchantOffers offers = s.entity().getOffers();
        if (offers.isEmpty()) {
            helper.fail("The herder should have meat for sale before the customer turns hostile");
            return;
        }
        UUID who = com.cybersicilian.exile_core.character.Characters.id(p);   // regard is kept per character (#1643)
        for (int i = 0; i < 5; i++) s.person().feel(who, Relationship.Event.HARMED);
        s.entity().setTradingPlayer(p);
        boolean nothing = s.entity().getOffers().stream().allMatch(MerchantOffer::isOutOfStock)
                && offers.stream().allMatch(MerchantOffer::isOutOfStock);
        s.entity().setTradingPlayer(null);
        if (!nothing) helper.fail("A hostile customer should find nothing to trade");
        else helper.succeed();
    }

    /** Hygiene (#909): a grimy customer pays more for the same meat; grimy and sick, the herder won't serve them. */
    @GameTest(template = "empty")
    public static void aGrimyCustomerPaysMoreAndAGrimySickOneIsTurnedAway(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        Item meat = goods("meat");
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), GRIMY);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        PlayerData d = ExileXp.of(p);
        Sicknesses ill = ExileBody.data(p).sicknesses();
        try {
            d.setGrimy(false);
            ill.cure(Sickness.Cure.RESTORATIVE_FLASK);
            long clean = meatPrice(s, p, meat);
            d.setGrimy(true);
            long grimy = meatPrice(s, p, meat);
            ill.sicken(Sickness.FOOD_POISONING, ExileBody.cfg());
            s.entity().setTradingPlayer(p);
            boolean refused = s.entity().getOffers().stream().allMatch(MerchantOffer::isOutOfStock);
            s.entity().setTradingPlayer(null);
            if (clean <= 0 || grimy <= clean) helper.fail("Grimy meat should cost more: " + clean + "c clean, " + grimy + "c grimy");
            else if (!refused) helper.fail("A grimy, sick customer should find the shop shut to them");
            else helper.succeed();
        } finally {
            d.setGrimy(false);
            ill.cure(Sickness.Cure.RESTORATIVE_FLASK);
        }
    }

    /** #1801: a worker's mood moves what their shop charges, as their Happiness line says ("You'll pay a bit more"). */
    @GameTest(template = "empty")
    public static void aHappyHerderChargesLessThanAMiserableOne(GameTestHelper helper) {
        Shop1 s = shop(helper, "butcher");
        Item meat = goods("meat");
        ServerPlayer p = customer(helper, 10_000);
        double was = s.person().needs.modifier;
        try {
            s.person().needs.modifier = 50;    // mood 100: joyful
            long joyful = meatPrice(s, p, meat);
            s.person().needs.modifier = -50;   // mood 0: miserable
            long miserable = meatPrice(s, p, meat);
            if (joyful <= 0 || miserable <= joyful) {
                helper.fail("A miserable herder should charge more than a joyful one: " + joyful + "c joyful, " + miserable + "c miserable");
            } else {
                helper.succeed();
            }
        } finally {
            s.person().needs.modifier = was;
        }
    }

    /** What the herder asks this customer for a lot of meat, in copper. */
    private static long meatPrice(Shop1 s, ServerPlayer p, Item meat) {
        s.entity().setTradingPlayer(p);
        MerchantOffers offers = s.entity().getOffers();
        int i = find(offers, meat, null);
        long copper = i < 0 ? -1 : Purse.value(offers.get(i).getCostA()) * offers.get(i).getCostA().getCount()
                + Purse.value(offers.get(i).getCostB()) * offers.get(i).getCostB().getCount();
        s.entity().setTradingPlayer(null);
        return copper;
    }

    /** The jobless hawk from a basket now (#2280, {@link #theJoblessSellFromABasket}); a guard has a post, and no shop. */
    @GameTest(template = "empty")
    public static void guardsKeepNoShop(GameTestHelper helper) {
        if (!shop(helper, "guard").entity().getOffers().isEmpty()) helper.fail("Guards keep no shop");
        else helper.succeed();
    }

    private static int countIn(GameTestHelper helper, Item item) {
        return ((ChestBlockEntity) helper.getBlockEntity(STORE)).countItem(item);
    }

    public static long coinsIn(ServerPlayer p) {
        long v = 0;
        for (ItemStack st : p.getInventory().items) v += Purse.value(st) * st.getCount();
        return v;
    }
}
