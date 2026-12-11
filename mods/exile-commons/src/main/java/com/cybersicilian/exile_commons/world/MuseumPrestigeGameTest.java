package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Museum prestige opens a specialist's later wares (#1178): a ware asking prestige 5 is not carried by a town that has
 * exhibited four species and is from the fifth. With Exile Frontier's Zoologist loaded and the ware's item present, her
 * shop gains the prestige-5 row (the tinted jar) at the fifth species.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MuseumPrestigeGameTest {
    private static final ResourceLocation ZOOLOGIST = ResourceLocation.fromNamespaceAndPath("exile_frontier", "zoologist");
    private static final int FIRST = 5;

    private MuseumPrestigeGameTest() {}

    @GameTest(template = "empty")
    public static void museumPrestigeOpensTheZoologistsLaterWares(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownShopGameTest.Shop1 shop = TownShopGameTest.shop(helper, "shepherd");
        Settlement s = shop.town().settlement;
        ResidentDefinition.Ware ware = new ResidentDefinition.Ware(ResourceLocation.withDefaultNamespace("glass"), 1, 100L,
                Optional.empty(), 1, Optional.empty(), Optional.empty(), FIRST, Optional.empty());

        Townsperson zoologist = new Townsperson(UUID.randomUUID(), ZOOLOGIST.toString());
        s.people.add(zoologist);
        ResidentDefinition def = ResidentDefinitions.get(ZOOLOGIST);
        String row = def == null ? null : row(def);

        for (int i = 1; i < FIRST; i++) s.exhibit("test:species_" + i);
        helper.assertTrue(s.prestige() == FIRST - 1, "four species exhibited, prestige " + s.prestige());
        helper.assertFalse(TownShop.carries(level, s, ware), "a prestige-5 ware is not carried at prestige 4");
        if (row != null) helper.assertFalse(sells(level, zoologist, row), "the Zoologist has no " + row + " row at prestige 4");

        s.exhibit("test:species_" + FIRST);
        s.exhibit("test:species_" + FIRST);   // a second exhibit of a species adds nothing
        helper.assertTrue(s.prestige() == FIRST, "five species exhibited, prestige " + s.prestige());
        helper.assertTrue(TownShop.carries(level, s, ware), "a prestige-5 ware is carried at prestige 5");
        if (row != null) helper.assertTrue(sells(level, zoologist, row), "the Zoologist sells her " + row + " row at prestige 5");
        helper.succeed();
    }

    /** The ware key of the Zoologist's first ware asking prestige {@link #FIRST} whose item exists, or null. */
    private static String row(ResidentDefinition def) {
        List<ResidentDefinition.Ware> wares = def.wares();
        for (int i = 0; i < wares.size(); i++) {
            ResidentDefinition.Ware w = wares.get(i);
            if (w.prestige() == FIRST && w.after().isEmpty() && BuiltInRegistries.ITEM.containsKey(w.item())) {
                return ZOOLOGIST + "#" + i;
            }
        }
        return null;
    }

    private static boolean sells(ServerLevel level, Townsperson zoologist, String row) {
        return TownShop.open(level, zoologist.id).wares().values().stream().anyMatch(lot -> row.equals(lot.key()));
    }
}
