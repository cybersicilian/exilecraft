package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Merchants pitch in the market (D6 follow-up, #2464): a merchant's stay in a town with a commercial district stands at
 * that district's middle, not the town's centre; with none it stands at the centre as before.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarketSquareGameTest {
    private MarketSquareGameTest() {
    }

    @GameTest(template = "ferry_crossing", timeoutTicks = 20)
    public static void escortPricesRespectTheMarketAndSplitOnlyPaidTrade(GameTestHelper h) {
        var side = com.cybersicilian.exile_commons.economy.ShopLots.Side.SELLS;
        var lot = new com.cybersicilian.exile_commons.economy.ShopLots.Lot(side, "grain", 3, 80, 2, 60);
        var sale = com.cybersicilian.exile_commons.economy.ShopLots.bestAsk(lot);
        h.assertTrue(sale.copper() == 60 && sale.units() == 3 && sale.uses() == 2, "Discount stops at the market floor");
        h.assertTrue(CaravanWork.share(109, 2) == 5 && CaravanWork.share(0, 3) == 0
                && CaravanWork.share(30, 0) == 0, "Split only whole garnets from actual proceeds");
        h.succeed();
    }

    /** A merchant without a leg in {@code town}: the daily pass starts their stay there. */
    private static Traveler stayIn(GameTestHelper h, SettlementData.Town town) {
        RoadsData data = new RoadsData();
        Merchant m = new Merchant(UUID.randomUUID(), "Test", town.dimension, town.settlement.id, town.settlement.name, 100);
        data.merchants.add(m);
        Map<UUID, RoadPlanner.TownView> views = Map.of(town.settlement.id, RoadsManager.view(town));
        MerchantCircuits.daily(h.getLevel().getServer(), data, views, List.of());
        return data.travelers.stream().filter(t -> m.id.equals(t.merchant)).findFirst().orElseThrow();
    }

    @GameTest(template = "ferry_crossing", timeoutTicks = 20)
    public static void aMerchantStaysInTheMarketDistrict(GameTestHelper h) {
        BlockPos c = h.absolutePos(new BlockPos(2, 1, 2));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, "Marketon");
        town.districts.paint(DistrictKind.COMMERCIAL, c.getX() + 30, c.getZ() + 30, c.getX() + 40, c.getZ() + 38,
                (x, z) -> true, c.getX(), c.getZ());
        Districts.District market = town.districts.largest(DistrictKind.COMMERCIAL).orElseThrow();
        Traveler t = stayIn(h, town);
        h.assertTrue(t.isStay(), "the merchant should be on a stay");
        h.assertTrue(market.cells.contains((int) Math.floor(t.toX), (int) Math.floor(t.toZ)),
                "the stay should stand in the market district, stands at " + t.toX + ", " + t.toZ);
        h.succeed();
    }

    @GameTest(template = "ferry_crossing", timeoutTicks = 20)
    public static void withNoMarketTheMerchantStaysAtTheCentre(GameTestHelper h) {
        BlockPos c = h.absolutePos(new BlockPos(2, 1, 2));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, "Plainton");
        Traveler t = stayIn(h, town);
        h.assertTrue(t.toX == town.center.getX() && t.toZ == town.center.getZ(),
                "with no market the stay should stand at the centre, stands at " + t.toX + ", " + t.toZ);
        h.succeed();
    }
}
