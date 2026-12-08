package com.cybersicilian.exile_command.delve;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CavernStaples;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.role.growth.SiteScore;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Resettle;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cavern towns 3, delve (#2663), what can be checked without a generated cavern town: the market leans the other way
 * (the same timber dearer below, the cave's own produce cheaper), a route slip names a real way and fades when it is
 * reached, the way down from a seamed layer is straight under the town and none is made up on the overworld, and freed
 * Runehands go to a cavern town with a free bed. Registered only with Exile Commons loaded.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class DelveGameTest {
    private DelveGameTest() {
    }

    private static Settlement town(String name, int folk) {
        Settlement s = new Settlement(UUID.randomUUID(), name, 10_000);
        for (int i = 0; i < folk; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        return s;
    }

    private static long price(Settlement s, String good) {
        Commodity c = DailyTick.goods.get(good).orElseThrow();
        return s.market.price(c, s.target(c));
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aCavernTownsPricesLeanTheOtherWay(GameTestHelper h) {
        Settlement surface = town("Surface", 10), cave = town("Cave", 10);
        cave.features.addAll(CavernStaples.features(SiteScore.Score.WATER));
        surface.market.setStock("timber", 5);
        cave.market.setStock("timber", 5);
        h.assertTrue(price(cave, "timber") > price(surface, "timber"),
                "timber is no dearer below at the same stock: " + price(cave, "timber") + " vs " + price(surface, "timber"));
        h.assertTrue(CavernStaples.of(cave.features).cheap().containsAll(List.of("produce", "fish")),
                "a wet cave does not give mushrooms and fish: " + CavernStaples.of(cave.features).cheap());
        for (int day = 0; day < 4; day++) CavernStaples.gather(cave);
        h.assertTrue(CavernStaples.gather(surface) == 0, "a surface town gathered from a cave");
        h.assertTrue(price(cave, "produce") < price(surface, "produce"),
                "the cave's produce is not cheaper: " + price(cave, "produce") + " vs " + price(surface, "produce"));
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aRouteSlipNamesItsWayAndFadesWhenReached(GameTestHelper h) {
        ResourceLocation dim = h.getLevel().dimension().location();
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        WaysDown.Way way = new WaysDown.Way("nether_roof", dim, at);
        ItemStack slip = RouteSlip.of(way);
        h.assertTrue(RouteSlip.way(slip).equals(Optional.of(way)), "the slip does not hold its way: " + RouteSlip.way(slip));
        h.assertTrue(RouteSlip.way(new ItemStack(net.minecraft.world.item.Items.PAPER)).isEmpty(), "plain paper read as a slip");
        h.assertTrue(RouteSlip.reached(way, dim, at.offset(3, 2, 3)), "standing by the way did not reach it");
        h.assertFalse(RouteSlip.reached(way, dim, at.offset(40, 0, 0)), "40 blocks off reached the way");
        h.assertFalse(RouteSlip.reached(way, ResourceLocation.parse("undergarden:undergarden"), at), "another layer reached it");
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.getInventory().add(slip);
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        h.assertTrue(RouteSlip.fade(p) == 1, "the slip did not fade at its way");
        h.assertTrue(p.getInventory().items.stream().noneMatch(s -> RouteSlip.way(s).isPresent()), "a used slip is still carried");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void theWayDownFromASeamedLayerIsUnderTheTown(GameTestHelper h) {
        h.assertTrue(WaysDown.floor(h.getLevel(), BlockPos.ZERO).isEmpty(), "the overworld's bedrock floor was sold as a way down");
        h.assertTrue("nether_roof".equals(WaysDown.FLOORS.get("undergarden:undergarden")), "the Undergarden's floor no longer leads to the Nether's roof");
        ResourceLocation ug = ResourceLocation.parse("undergarden:undergarden");
        List<WaysDown.Way> ways = List.of(new WaysDown.Way("far", ug, new BlockPos(500, 0, 0)),
                new WaysDown.Way("near", ug, new BlockPos(30, 0, 0)),
                new WaysDown.Way("other_layer", ResourceLocation.parse("minecraft:overworld"), new BlockPos(1, 0, 0)));
        h.assertTrue(WaysDown.nearest(ways, ug, BlockPos.ZERO).map(WaysDown.Way::kind).equals(Optional.of("near")),
                "the guide did not pick the nearest way in their layer");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void freedRunehandsGoWhereThereIsABed(GameTestHelper h) {
        UUID full = UUID.randomUUID(), far = UUID.randomUUID(), happy = UUID.randomUUID();
        Migration.Place mines = new Migration.Place(new UUID(0, 0), 0, 0, 0, 0);
        Optional<Migration.Place> to = Resettle.choose(mines, List.of(
                new Migration.Place(full, 50, 0, 80, 0), new Migration.Place(far, 3000, 0, 20, 2)));
        h.assertTrue(to.map(Migration.Place::id).equals(Optional.of(far)), "a freed Runehand went to a full town or nowhere");
        to = Resettle.choose(mines, List.of(new Migration.Place(far, 3000, 0, 20, 2), new Migration.Place(happy, 200, 0, 70, 1)));
        h.assertTrue(to.map(Migration.Place::id).equals(Optional.of(happy)), "Migration's happiest town in reach was passed over");
        h.assertTrue(Resettle.choose(mines, List.of(new Migration.Place(full, 50, 0, 80, 0))).isEmpty(), "someone settled with no bed free");
        Settlement cave = town("Cave", 0);
        cave.features.add(Settlement.CAVERN);
        h.assertTrue(Resettle.CAVERN_TOWNS.test(cave) && !Resettle.CAVERN_TOWNS.test(town("Surface", 0)), "the cavern-town test is wrong");
        h.succeed();
    }

    /** #2765: a cavern town founded before #2663 (a site score in its book, no features) gets them at start, once. */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void anOldCavernTownIsBackfilledOnce(GameTestHelper h) {
        SettlementData.Town old = SettlementData.get(h.getLevel().getServer())
                .found(h.getLevel(), h.absolutePos(new BlockPos(1, 1, 1)), "Backfill " + UUID.randomUUID());
        TownBuilds.Town book = TownBuilds.get(h.getLevel()).town(old.settlement.id);
        book.cavernSite = SiteScore.Score.WATER;
        h.assertFalse(old.settlement.features.contains(Settlement.CAVERN), "a fresh town is already a cavern town");
        h.assertTrue(CavernStaples.backfill(h.getLevel().getServer()) >= 1, "the backfill changed no town");
        h.assertTrue(old.settlement.features.containsAll(List.of(Settlement.CAVERN, CavernStaples.ANY, CavernStaples.WATER)),
                "the old cavern town lacks its features: " + old.settlement.features);
        h.assertFalse(CommonsTowns.cavern(h.getLevel(), old.settlement.id, book.cavernSite), "a second backfill changed the town again");
        h.succeed();
    }
}
