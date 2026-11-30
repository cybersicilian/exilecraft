package com.cybersicilian.exile_frontier.town;

import com.cybersicilian.exile_commons.commission.CommissionData;
import com.cybersicilian.exile_commons.world.TownShopGameTest;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Shop;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Builder sells a paid commission's reward (#486): nothing before the town has done the brief; after, the reward
 * is offered for coins, one a day.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BuilderShopGameTest {
    private static final ResourceLocation TAVERN = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "town_tavern");

    private BuilderShopGameTest() {}

    private static int banner(MerchantOffers offers) {
        for (int i = 0; i < offers.size(); i++) if (offers.get(i).getResult().is(Items.FLOW_BANNER_PATTERN)) return i;
        return -1;
    }

    @GameTest(template = "empty")
    public static void theBuilderSellsAPaidCommissionsRewardOnceADay(GameTestHelper h) {
        TownShopGameTest.Shop1 shop = TownShopGameTest.shop(h, null);
        TownspersonEntity e = shop.entity();
        Townsperson builder = new Townsperson(e.getUUID(), "exile_frontier:builder");
        shop.town().settlement.people.remove(shop.person());
        shop.town().settlement.people.add(builder);
        if (banner(e.getOffers()) >= 0) {
            h.fail("The Builder sells the tavern's reward before the town has built it");
            return;
        }
        CommissionData.get(h.getLevel().getServer()).markDone(shop.town().settlement.id, TAVERN);
        ServerPlayer p = TownShopGameTest.customer(h, 100_000);
        e.setTradingPlayer(p);
        p.containerMenu = new MerchantMenu(1, p.getInventory(), e);
        int at = banner(e.getOffers());
        if (at < 0) {
            e.setTradingPlayer(null);
            h.fail("The Builder should sell the tavern's reward once paid, offered " + e.getOffers());
            return;
        }
        long purse = Purse.balance(p);
        boolean bought = Shop.trade(p, at, false) == 1;
        long paid = purse - Purse.balance(p);
        e.setTradingPlayer(null);
        e.setTradingPlayer(p);
        int again = banner(e.getOffers());
        boolean soldOut = again < 0 || e.getOffers().get(again).isOutOfStock();
        e.setTradingPlayer(null);
        if (!bought || paid <= 0 || p.getInventory().countItem(Items.FLOW_BANNER_PATTERN) != 1)
            h.fail("Buying the banner pattern didn't go through (paid " + paid + "c)");
        else if (!soldOut) h.fail("The Builder sells the reward once a day");
        else h.succeed();
    }
}
