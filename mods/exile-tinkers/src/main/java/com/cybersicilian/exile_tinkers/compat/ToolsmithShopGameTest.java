package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownShopGameTest;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Shop;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * A toolsmith sells a whole Tinkers tool for coins (#754): Exile Commons' shop makes its goods with Core's
 * {@code gear.Wares}, and {@link TinkersWares} builds the tool from real materials, so the customer gets a pickaxe,
 * not an empty shell. Reuses Commons' shop fixture ({@link TownShopGameTest#shop}).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ToolsmithShopGameTest {
    private ToolsmithShopGameTest() {}

    @GameTest(template = "empty")
    public static void aToolsmithSellsAWholeTinkersToolForCoins(GameTestHelper helper) {
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, "toolsmith");
        TownShopGameTest.stock(helper, "tools", 10);   // in the town's storage, which is its stock (#1002)
        Item tool = TownShop.goods("tools").orElse(null);
        if (!(tool instanceof IModifiable)) {
            helper.fail("The tools commodity should deal in a Tinkers tool first, not " + tool);
            return;
        }
        ServerPlayer p = TownShopGameTest.customer(helper, 100_000);
        s.entity().setTradingPlayer(p);
        p.containerMenu = new MerchantMenu(1, p.getInventory(), s.entity());
        MerchantOffers offers = s.entity().getOffers();
        int at = -1;
        for (int i = 0; i < offers.size(); i++) if (offers.get(i).getResult().is(tool)) at = i;
        if (at < 0) {
            helper.fail("The toolsmith should sell " + tool + ", offered " + offers);
            s.entity().setTradingPlayer(null);
            return;
        }
        long purse = Purse.balance(p);
        boolean bought = Shop.trade(p, at, false) == 1;
        long paid = purse - Purse.balance(p);
        ItemStack got = ItemStack.EMPTY;
        for (ItemStack st : p.getInventory().items) if (st.is(tool)) got = st;
        s.entity().setTradingPlayer(null);
        if (!bought || got.isEmpty() || paid <= 0) helper.fail("Buying the tool didn't go through (paid " + paid + "c)");
        else if (ToolStack.from(got).getMaterials().size() == 0 || ToolStack.from(got).isBroken())
            helper.fail("The toolsmith sold an empty shell: " + got.getComponentsPatch());
        else helper.succeed();
    }
}
