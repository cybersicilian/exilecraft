package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Shops by place (#2281): two towns of different land and size list different rosters, each shop kept by one of
 * their folk; an import is dearer than where it was made and names its town; a shop's odd lots change over a week.
 * The towns are on the books only (no bodies), set to their size and land by hand, and forgotten at the end.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownShopsGameTest {
    private TownShopsGameTest() {}

    private static SettlementData.Town town(GameTestHelper helper, BlockPos at, String name, Tier tier, Set<String> land,
                                            String... trades) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(at), name);
        town.settlement.tier = tier;
        town.settlement.biomes.addAll(land);
        for (String trade : trades) {
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = trade;
            town.settlement.people.add(p);
        }
        return town;
    }

    private static void forget(GameTestHelper helper, SettlementData.Town... towns) {
        SettlementData data = SettlementData.get(helper.getLevel().getServer());
        for (SettlementData.Town t : towns) data.forget(t.settlement.id);
    }

    private static UUID keeperOf(ServerLevel level, SettlementData.Town town, ShopRoster.Kind kind) {
        for (Map.Entry<UUID, ShopRoster.Kind> e : TownShops.keepers(level, town).entrySet()) {
            if (e.getValue() == kind) return e.getKey();
        }
        return null;
    }

    @GameTest(template = "empty")
    public static void twoTownsOfDifferentLandAndSizeListDifferentShops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town coast = town(helper, new BlockPos(1, 2, 1), "Roster Coast", Tier.VILLAGE,
                Set.of("c:is_ocean", "c:is_beach"), "fisher", "salter", "farmer");
        SettlementData.Town peak = town(helper, new BlockPos(3, 2, 3), "Roster Peak", Tier.TOWN,
                Set.of("c:is_mountain"), "miner", "mason", "smith", "farmer", "cook");
        try {
            List<ShopRoster.Kind> a = TownShops.roster(level, coast), b = TownShops.roster(level, peak);
            if (!a.equals(List.of(ShopRoster.Kind.FISHMONGER, ShopRoster.Kind.CHANDLER))) {
                helper.fail("A coast village should have a fishmonger and a chandler: " + a);
                return;
            }
            if (b.size() != ShopRoster.slots(Tier.TOWN, false) || !b.contains(ShopRoster.Kind.MASON) || b.equals(a)
                    || b.contains(ShopRoster.Kind.FISHMONGER)) {
                helper.fail("A mountain town should list four shops of its own, a mason among them: " + b);
                return;
            }
            UUID fishmonger = keeperOf(level, coast, ShopRoster.Kind.FISHMONGER);
            if (fishmonger == null || !"fisher".equals(coast.settlement.person(fishmonger).map(p -> p.profession).orElse(""))) {
                helper.fail("The fisher should keep the fishmonger's");
                return;
            }
            if (TownShops.keepers(level, peak).size() != 4 || !TownShop.keeps(level, fishmonger)) {
                helper.fail("Every roster shop with a free hand is kept, and its keeper keeps a shop");
                return;
            }
            List<Component> readout = TownShops.readout(level, coast);
            if (readout.size() != 1 + a.size()) {
                helper.fail("/commons shops should list the roster: " + readout.size() + " lines");
                return;
            }
            coast.settlement.tier = Tier.HAMLET;
            if (!TownShops.roster(level, coast).isEmpty()) {
                helper.fail("A hamlet has only its working folk's shops");
                return;
            }
            helper.succeed();
        } finally {
            forget(helper, coast, peak);
        }
    }

    @GameTest(template = "empty")
    public static void anImportIsDearerThanAtItsSourceAndNamesIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town farms = town(helper, new BlockPos(1, 2, 1), "Import Farms", Tier.VILLAGE,
                Set.of("c:is_plains"), "farmer", "gardener");
        SettlementData.Town port = town(helper, new BlockPos(3, 2, 3), "Import Port", Tier.VILLAGE,
                Set.of("c:is_ocean", "c:is_beach"), "fisher", "mason");
        Transport.Link road = new Transport.Link(farms.settlement.id, port.settlement.id, 600);
        road.built = Transport.Kind.ROAD;
        data.link(road);
        try {
            Commodity grain = DailyTick.goods.get("grain").orElseThrow();
            Item item = TownShop.goods("grain").orElseThrow();
            farms.settlement.market.setStock("grain", farms.settlement.target(grain));
            port.settlement.market.setStock("grain", Math.max(256, port.settlement.target(grain) * 6));   // plenty: cheap by its own market
            if (!TownShops.roster(level, port).contains(ShopRoster.Kind.IMPORTER)) {
                helper.fail("A town a road reaches should have an importer: " + TownShops.roster(level, port));
                return;
            }
            if (TownShops.imports(level, port).stream().noneMatch(i -> i.commodity().equals("grain") && i.from() == farms)) {
                helper.fail("Grain should come to the port from the farms");
                return;
            }
            UUID importer = keeperOf(level, port, ShopRoster.Kind.IMPORTER);
            TownShop.Stall stall = TownShop.open(level, importer);
            MerchantOffer offer = null;
            for (MerchantOffer o : stall.offers()) if (o.getResult().is(item)) offer = o;
            ShopLots.Lot lot = offer == null ? null : stall.lots().get(offer);
            if (lot == null) {
                helper.fail("The importer should sell the grain that came down the road");
                return;
            }
            long there = farms.settlement.market.price(grain, farms.settlement.target(grain)) * lot.units();
            if (lot.copper() <= there) {
                helper.fail(lot.units() + " grain cost " + lot.copper() + "c at the port and " + there + "c where it was grown");
                return;
            }
            if (!TownShops.imported(offer.getResult())
                    || !offer.getResult().getOrDefault(net.minecraft.core.component.DataComponents.LORE,
                            net.minecraft.world.item.component.ItemLore.EMPTY).lines().toString().contains("Import Farms")) {
                helper.fail("The grain's card should name the farms");
                return;
            }
            port.settlement.market.setStock("grain", 0);
            Townsperson keeper = port.settlement.person(importer).orElseThrow();
            boolean offers = TownShop.open(level, importer).offers().stream().anyMatch(o -> o.getResult().is(item));
            if (offers || TownShops.expects(level, port, keeper).isEmpty()) {
                helper.fail("Out of grain, the importer offers none and says when more is due; still offered " + offers + ", says "
                        + TownShops.expects(level, port, keeper) + ", roster " + TownShops.roster(level, port) + ", stock "
                        + port.settlement.market.stock("grain"));
                return;
            }
            helper.succeed();
        } finally {
            data.unlink(farms.settlement.id, port.settlement.id);
            forget(helper, farms, port);
        }
    }

    @GameTest(template = "empty")
    public static void aShopsStockChangesOverAWeek(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = town(helper, new BlockPos(1, 2, 1), "Odd Lots", Tier.VILLAGE,
                Set.of("c:is_plains"), "farmer", "gardener");
        try {
            for (String good : List.of("grain", "produce", "cloth", "glass", "tools", "meals", "timber")) {
                Commodity c = DailyTick.goods.get(good).orElseThrow();
                town.settlement.market.setStock(good, Math.max(128, town.settlement.target(c) * 4));
            }
            UUID keeper = keeperOf(level, town, ShopRoster.Kind.CORN_FACTOR);
            if (keeper == null) {
                helper.fail("A plains village should have a corn factor: " + TownShops.roster(level, town));
                return;
            }
            long day = town.settlement.day;
            Set<Set<String>> seen = new HashSet<>();
            List<String> log = new ArrayList<>();
            for (int d = 0; d < 7; d++) {
                town.settlement.day = day + d;
                Set<String> sold = new TreeSet<>();
                TownShop.Stall stall = TownShop.open(level, keeper);
                stall.lots().values().forEach(l -> {
                    if (l.side() == ShopLots.Side.SELLS) sold.add(l.commodity());
                });
                if (!sold.contains("grain")) {
                    helper.fail("The corn factor should sell grain every day: " + sold);
                    return;
                }
                seen.add(sold);
                log.add(sold.toString());
            }
            town.settlement.day = day;
            if (seen.size() < 2) {
                helper.fail("A week should change what the shop has: " + log);
                return;
            }
            helper.succeed();
        } finally {
            forget(helper, town);
        }
    }
}
