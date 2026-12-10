package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The town Scribe sells words by the town's act (#549, {@link ProfessionWares}): in an Act 2 town every ware is an
 * Iron's scroll from an evocation, lightning, ice, nature or holy table (glyphs open at Act 3, deck cards at 3); in an
 * Act 0 town the Scribe has none. The stock loads from {@code profession_wares/scribe.json}; without Iron's Spells its
 * tables are absent and the Act 2 town sells nothing, which the test accepts.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScribeWaresGameTest {
    private static final Set<String> ACT_TWO = Set.of("evocation", "lightning", "ice", "nature", "holy");

    private ScribeWaresGameTest() {}

    @GameTest(template = "empty")
    public static void scribeSellsTheTownsActsWords(GameTestHelper helper) {
        ProfessionWares.Stock stock = ProfessionWares.of("scribe").orElse(null);
        helper.assertTrue(stock != null, "the Scribe's stock loaded");
        TownShopGameTest.Shop1 shop = TownShopGameTest.shop(helper, "scribe");
        SettlementData.Town town = shop.town();
        helper.assertTrue(ProfessionWares.today(helper.getLevel(), town, "scribe", 0).isEmpty(), "an Act 0 town's Scribe sells no words");
        List<ProfessionWares.Offered> two = ProfessionWares.today(helper.getLevel(), town, "scribe", 2);
        boolean irons = ModList.get().isLoaded("irons_spellbooks");
        helper.assertTrue(!irons || two.size() == ACT_TWO.size(), "an Act 2 town's Scribe sells one scroll per open school, got " + two.size());
        for (ProfessionWares.Offered w : two) {
            ProfessionWares.Ware ware = stock.wares().get(Integer.parseInt(w.key().substring(w.key().indexOf('#') + 1)));
            helper.assertTrue(ware.act() <= 2, "a ware past Act 2 is offered: " + w.key());
            String school = ware.loot().map(ResourceLocation::getPath).map(p -> p.substring(p.lastIndexOf('/') + 1)).orElse("");
            helper.assertTrue(ACT_TWO.contains(school), "an Act 2 ware outside the five schools: " + school);
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(w.goods().getItem()).toString().equals("irons_spellbooks:scroll"),
                    "an Act 2 ware is a scroll");
            helper.assertTrue(w.copper() > 0, "a ware is priced in coins");
        }
        helper.succeed();
    }
}
