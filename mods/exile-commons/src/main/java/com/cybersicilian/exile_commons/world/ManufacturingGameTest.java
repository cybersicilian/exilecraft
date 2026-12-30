package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.MarketBuyer;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Shop;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Check the loaded registry, a genuine merchant transaction and the funded town counter. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ManufacturingGameTest {
    private ManufacturingGameTest() {}

    @GameTest(template = "empty", batch = "workshop_items")
    public static void everyLoadedWorkshopProductMapsBackToItsOwnBill(GameTestHelper h) {
        var orders = DailyTick.goods.workshops().batches();
        h.assertTrue(!orders.isEmpty(), "Workshop rows did not load");
        // A development server may have only the Commons dependencies. In the pack, require every supplier.
        boolean full = ModList.get().isLoaded("create") && ModList.get().isLoaded("cgs")
                && ModList.get().isLoaded("immersive_melodies") && ModList.get().isLoaded("satiscraftory");
        for (var order : orders) {
            String id = order.product();
            var item = TownShop.goods(id);
            if (!full && item.isEmpty()) continue;
            h.assertTrue(item.isPresent(), "No product on the counter for " + id);
            var stock = EconomyData.commodityFor(new ItemStack(item.orElseThrow()));
            h.assertTrue(stock.isPresent() && stock.get().id().equals(id), "Wrong commodity for " + id);
        }
        var box = new ItemStack(TownShop.goods("chests").orElseThrow());
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        h.assertTrue(EconomyData.commodityFor(box).isEmpty(), "A full box was counted as empty");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "workshop_joiner")
    public static void aBuilderSellsActualFittingsFromFiniteStock(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "builder");
        var s = shop.town().settlement;
        s.tier = Tier.VILLAGE;
        for (String good : List.of("hinges", "boards", "pegs", "frames", "casements")) shop.market().setStock(good, 12);
        var buyer = TownShopGameTest.customer(h, 10_000);
        var stall = TownShop.listPrices(h.getLevel(), shop.town(), shop.person(), buyer, Map.of(), null);
        var products = stall.lots().values().stream().filter(l -> l.side() == ShopLots.Side.SELLS)
                .map(ShopLots.Lot::commodity).toList();
        h.assertTrue(products.containsAll(List.of("boards", "pegs", "frames", "hinges")), "Builder offered " + products);
        if (ProfessionWares.townAct(h.getLevel(), shop.town().center) == 0)
            h.assertTrue(!products.contains("casements"), "A closed act supplied a casement");
        var hinges = TownShop.goods("hinges").orElseThrow();
        var offers = shop.entity().getOffers();
        int slot = -1;
        for (int i = 0; i < offers.size(); i++) if (offers.get(i).getResult().is(hinges)) slot = i;
        h.assertTrue(slot >= 0, "No hinge transaction");
        int n = offers.get(slot).getResult().getCount();
        long purse = Purse.balance(buyer), coins = shop.market().treasury();
        double stock = shop.market().stock("hinges");
        int before = buyer.getInventory().countItem(hinges);
        shop.entity().setTradingPlayer(buyer);
        try {
            buyer.containerMenu = new MerchantMenu(1, buyer.getInventory(), shop.entity());
            h.assertTrue(Shop.trade(buyer, slot, false) == 1, "The quoted sale was refused");
            long cost = purse - Purse.balance(buyer);
            h.assertTrue(cost > 0 && shop.market().treasury() == coins + cost, "Coin settlement disagrees");
            h.assertTrue(shop.market().stock("hinges") == stock - n, "Stock not debited");
            h.assertTrue(buyer.getInventory().countItem(hinges) == before + n, "Customer did not receive the lot");
            shop.market().setStock("hinges", 0);
            h.assertTrue(Shop.trade(buyer, slot, false) == 0, "A stale lot respawned the hinges");
            var depleted = TownShop.listPrices(h.getLevel(), shop.town(), shop.person(), buyer, Map.of(), null);
            var restock = depleted.lots().values().stream().filter(l -> l.commodity().equals("hinges")).toList();
            h.assertTrue(restock.size() == 1 && restock.getFirst().side() == ShopLots.Side.BUYS,
                    "A joiner with no hinges should place one order");
        } finally {
            shop.entity().setTradingPlayer(null);
            buyer.containerMenu = buyer.inventoryMenu;
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "workshop_surplus")
    public static void fullOrdersReturnUnsoldInputs(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "builder");
        var seller = TownShopGameTest.customer(h, 0);
        var buyer = new MarketBuyer();
        var pegs = new ItemStack(TownShop.goods("pegs").orElseThrow(), 64);
        shop.market().setStock("pegs", 0);
        var quote = buyer.quote(seller, pegs).orElseThrow();
        long treasury = shop.market().treasury();
        long paid = buyer.sell(seller, pegs);
        h.assertTrue(paid > 0 && paid == quote.copper() && treasury - paid == shop.market().treasury(),
                "Counter payout disagrees with the funded quote");
        int remaining = pegs.getCount();
        h.assertTrue(remaining > 0 && remaining < 64 && shop.market().stock("pegs") == 64 - remaining,
                "The unfilled order disappeared");
        h.assertTrue(buyer.sell(seller, pegs) == 0 && pegs.getCount() == remaining, "A full order still paid");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "workshop_imports")
    public static void specialStockUsesTheSameActAndResaleLimit(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "smith");
        var town = shop.town();
        town.settlement.tier = Tier.TOWN;
        var stall = TownShop.Stall.empty(h.getLevel().getGameTime());
        TownShop.sellWare(stall, town, new ItemStack(Items.LANTERN, 2), "keeper#1", 1, 1, .25, true);
        h.assertTrue(stall.offers().size() == 1, "Missing independent shipment");
        var offer = stall.offers().getFirst();
        var ware = stall.wares().get(offer);
        h.assertTrue(ware.limit() > 1 && ware.discount(90).copper() >= ware.limit(),
                "An imported bundle could be split and sold back above cost");
        h.assertTrue(!TownShop.available(town, offer, ware, 0)
                && TownShop.available(town, offer, ware, 1), "Imports ignored town technology");
        town.waresDay = town.settlement.day;
        town.waresSold.put(ware.key(), 1);
        h.assertTrue(!TownShop.available(town, offer, ware, 1), "Two counters could sell one shipment twice");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "workshop_overlap")
    public static void theCounterAndBuilderCannotBothSpendTheSameDemand(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "builder");
        var seller = TownShopGameTest.customer(h, 0);
        var item = TownShop.goods("pegs").orElseThrow();
        var stock = new ItemStack(item, 64);
        shop.market().setStock("pegs", 0);
        shop.entity().setTradingPlayer(seller);
        try {
            var menu = new MerchantMenu(1, seller.getInventory(), shop.entity());
            seller.containerMenu = menu;
            h.assertTrue(menu.getOffers().stream().anyMatch(o -> o.getCostA().is(item)), "No builder bid");
            var quote = ShopValues.quote(seller, menu, stock).orElseThrow();
            long paid = ShopValues.sell(seller, menu, stock);
            h.assertTrue(paid > 0 && paid == quote.copper() && Purse.balance(seller) == paid, "Double-counted order");
            h.assertTrue(!stock.isEmpty() && stock.getCount() < 64, "Unsold pegs disappeared");
            var chest = new ItemStack(TownShop.goods("chests").orElseThrow());
            chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
            h.assertTrue(ShopValues.quote(seller, menu, chest).isEmpty()
                    && ShopValues.sell(seller, menu, chest) == 0 && !chest.isEmpty(), "Packed crate traded as empty");
        } finally {
            shop.entity().setTradingPlayer(null);
            seller.containerMenu = seller.inventoryMenu;
        }
        h.succeed();
    }
}
