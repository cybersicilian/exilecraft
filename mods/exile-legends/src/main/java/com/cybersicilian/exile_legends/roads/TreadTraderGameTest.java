package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_wilderness.world.tread.TreadRoutes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TreadTraderGameTest {
    private TreadTraderGameTest() {}

    @GameTest(template = "empty")
    public static void stableIdentityAndFiniteOffersSurviveReload(GameTestHelper h) {
        if (RoadsInit.TREAD_TRADER == null) { h.fail("Tread requires Exile Wilderness"); return; }
        var a = new BlockPos(0, 0, 0); var b = new BlockPos(1, 0, 0);
        var road = new TreadRoutes.Road(a, b, List.of(a, b));
        h.assertTrue(TreadCaravans.identity(h.getLevel(), road, "trader")
                .equals(TreadCaravans.identity(h.getLevel(), road, "trader")), "stable trader identity");
        h.assertFalse(TreadCaravans.identity(h.getLevel(), road, "trader")
                .equals(TreadCaravans.identity(h.getLevel(), road, "crab")), "distinct caravan members");
        TreadTrader trader = RoadsInit.TREAD_TRADER.get().create(h.getLevel());
        h.assertTrue(trader != null, "trader created");
        trader.bind(road);
        trader.getOffers().get(0).increaseUses();
        CompoundTag saved = trader.saveWithoutId(new CompoundTag());
        TreadTrader restored = RoadsInit.TREAD_TRADER.get().create(h.getLevel());
        h.assertTrue(restored != null, "trader restored");
        restored.load(saved);
        h.assertTrue(restored.getOffers().get(0).getUses() == 1, "sold stock remains sold");
        h.succeed();
    }
}
