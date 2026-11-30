package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.MerchantCoins;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Exile Core's merchant hook (#640) with Commons' coins in the pack: another mod's emerald prices and emerald payouts
 * become coins at the data rate (an emerald is a silver coin), and stock and uses carry over.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MerchantCoinsGameTest {
    private MerchantCoinsGameTest() {}

    @GameTest(template = "empty")
    public static void emeraldTradesBecomeCoins(GameTestHelper helper) {
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.COD, 2), 12, 2, 0.05f));
        offers.add(new MerchantOffer(new ItemCost(Items.STRING, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05f));
        offers.add(new MerchantOffer(new ItemCost(Items.COD, 6), Optional.empty(), new ItemStack(Items.BREAD), 0, 8, 1, 0.05f));
        MerchantOffer untouched = offers.get(2);
        int changed = MerchantCoins.convert(offers);

        MerchantOffer buy = offers.get(0), sell = offers.get(1);
        helper.assertTrue(changed == 2, "two emerald offers should change, not " + changed);
        helper.assertTrue(Purse.value(buy.getCostA()) > 0 && ShopPrice.coins(buy) == 300,
                "3 emeralds should cost 300 copper in coins, not " + ShopPrice.coins(buy));
        helper.assertTrue(buy.getResult().is(Items.COD) && buy.getMaxUses() == 12, "the goods and stock stay");
        helper.assertTrue(ShopPrice.buysFromPlayer(sell) && ShopPrice.payout(sell) == 100,
                "an emerald payout should be a silver coin, not " + ShopPrice.payout(sell));
        helper.assertTrue(offers.get(2) == untouched, "an offer with no emerald is left alone");
        helper.assertTrue(offers.stream().noneMatch(o -> o.getCostA().is(Items.EMERALD) || o.getResult().is(Items.EMERALD)),
                "no emerald is left in the offers");
        helper.succeed();
    }
}
