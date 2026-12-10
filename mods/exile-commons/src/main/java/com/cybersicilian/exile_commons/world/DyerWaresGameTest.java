package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.vanity.dye.DyeKind;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.cybersicilian.exile_core.vanity.dye.WearableDyeItem;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Dyer (#1537, {@code profession_wares/dyer.json} from tools/progression/gen_dyes.py): a town on no rare dye
 * plant's land sells the sixteen paints and two coats; a town on the wispbell's land sells the wispbell's Firefly Glow
 * too, from Act 1; and the Dyer buys an Act 0 plant (pearlrush) for coins out of the town's treasury, but not an Act 8
 * one (starwort) yet. The buying half is skipped when Exile Wilderness, which grows the plants, is absent.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DyerWaresGameTest {
    /** The 16 paints and the two coats. */
    private static final int PAINTS = 18;
    private static final String WISPBELL_LAND = "exile_wilderness:dye_plant/wispbell";

    private DyerWaresGameTest() {}

    @GameTest(template = "empty")
    public static void dyerSellsItsLandsDyesAndBuysPlants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(ProfessionWares.of("dyer").isPresent(), "the Dyer's stock loaded");
        TownShopGameTest.Shop1 shop = TownShopGameTest.shop(helper, "dyer");
        SettlementData.Town town = shop.town();

        town.settlement.biomes.clear();
        List<ProfessionWares.Offered> bare = ProfessionWares.today(level, town, "dyer", 1);
        helper.assertTrue(bare.size() == PAINTS, "a town on no dye plant's land sells the paints and coats, got " + bare.size());
        helper.assertTrue(bare.stream().allMatch(w -> w.goods().is(Paints.PAINT.get())), "a town on no dye plant's land sells only paint");

        town.settlement.biomes.add(WISPBELL_LAND);
        helper.assertTrue(ProfessionWares.today(level, town, "dyer", 0).stream().noneMatch(DyerWaresGameTest::dye),
                "the wispbell's dye is not sold before Act 1");
        List<ProfessionWares.Offered> dyes = ProfessionWares.today(level, town, "dyer", 1).stream().filter(DyerWaresGameTest::dye).toList();
        helper.assertTrue(dyes.size() == 1 && "firefly_glow".equals(kind(dyes.get(0).goods())),
                "a town on the wispbell's land sells its Firefly Glow, got " + dyes.size() + " dyes");

        Item pearlrush = BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_wilderness:pearlrush"));
        Item starwort = BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_wilderness:starwort"));
        if (pearlrush != Items.AIR) {
            List<ProfessionWares.Wanted> wants = ProfessionWares.wanted("dyer", 0);
            helper.assertTrue(wants.stream().anyMatch(w -> w.goods().is(pearlrush)), "an Act 0 Dyer buys pearlrush");
            helper.assertTrue(wants.stream().noneMatch(w -> w.goods().is(starwort)), "an Act 0 Dyer doesn't buy starwort");
            TownShop.Stall stall = TownShop.open(level, shop.person().id);
            MerchantOffer buy = stall.offers().stream()
                    .filter(o -> o.getItemCostA().itemStack().is(pearlrush)).findFirst().orElse(null);
            helper.assertTrue(buy != null, "the Dyer's shop offers coins for pearlrush");
            long paid = stall.wares().get(buy).copper(), before = shop.market().treasury();
            TownShop.settle(level, shop.person().id, stall, buy, null);
            helper.assertTrue(paid > 0 && shop.market().treasury() == before - paid,
                    "the town's treasury pays for the plant: " + before + " less " + paid + " is " + shop.market().treasury());
        }
        helper.succeed();
    }

    private static boolean dye(ProfessionWares.Offered w) {
        return w.goods().is(Dyes.WEARABLE_DYE.get());
    }

    private static String kind(ItemStack dye) {
        Holder<DyeKind> k = WearableDyeItem.kind(dye);
        return k == null ? "" : k.unwrapKey().map(key -> key.location().getPath()).orElse("");
    }
}
