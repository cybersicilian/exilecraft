package com.cybersicilian.exile_command.delve;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CavernStaples;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.role.growth.SiteScore;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile.rules.work.Escort;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Escorts;
import com.cybersicilian.exile_commons.world.Resettle;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.world.structure.Descents;
import com.cybersicilian.exile_core.world.structure.KnownWays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cavern towns 3, delve (#2663), what can be checked without a generated cavern town: the market leans the other way
 * (the same timber dearer below, the cave's own produce cheaper), a route slip names a real way and fades when it is
 * reached, the way down from a seamed layer is straight under the town and none is made up on the overworld, and freed
 * Runehands go to a cavern town with a free bed. #2764: a way another mod placed (through Core's {@code Descents}) is
 * sold, and a hired guide stops at the way with you, waits when you fall behind, and walks home. Registered only with
 * Exile Commons loaded.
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

    /** #2779: a way is ranked by what reaching it costs, the walk plus four blocks a block dug, so a made way beats a bare dig. */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aMadeWayBeatsABareDigUnderTheTown(GameTestHelper h) {
        ResourceLocation ug = ResourceLocation.parse("undergarden:undergarden");
        BlockPos hall = new BlockPos(0, 60, 0);
        WaysDown.Way seam = new WaysDown.Way("nether_roof", ug, new BlockPos(0, -58, 0), 118);
        WaysDown.Way lift = new WaysDown.Way("hub_lift", ug, new BlockPos(20, 60, 3));
        WaysDown.Way farLift = new WaysDown.Way("hub_lift", ug, new BlockPos(600, 60, 0));
        h.assertTrue(seam.cost(hall) == 118 * WaysDown.DIG_COST, "the seam's cost is not its dig: " + seam.cost(hall));
        h.assertTrue(WaysDown.nearest(List.of(seam, lift), ug, hall).equals(Optional.of(lift)),
                "the guide sold the bare seam under the hall over the hub's lift 20 blocks off");
        h.assertTrue(WaysDown.nearest(List.of(seam), ug, hall).equals(Optional.of(seam)), "with nothing made the seam is not sold");
        h.assertTrue(WaysDown.nearest(List.of(seam, farLift), ug, hall).equals(Optional.of(seam)),
                "a lift 600 blocks off was sold over a 118-block dig under the town");
        ItemStack slip = RouteSlip.of(seam);
        h.assertTrue(RouteSlip.way(slip).equals(Optional.of(seam)), "the slip lost its way's dig: " + RouteSlip.way(slip));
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

    /** #2764: a way down another mod placed reaches the guide through Exile Core's {@code Descents}. */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aPlacedWayDownIsSoldThroughCore(GameTestHelper h) {
        int marker = -4_000 + h.getLevel().getRandom().nextInt(1_000); // answers only this test's asks
        ResourceLocation dim = h.getLevel().dimension().location();
        Descents.register((level, from) -> from.getY() == marker
                ? List.of(new Descents.Way("test_near", dim, from.offset(300, 0, 0)), new Descents.Way("test_far", dim, from.offset(900, 0, 0)))
                : List.of());
        // Far off the globe, so no real burrow or the Descent is nearer than the test's ways.
        Optional<WaysDown.Way> way = WaysDown.nearest(h.getLevel(), new BlockPos(40_000, marker, 40_000));
        h.assertTrue(way.map(WaysDown.Way::kind).equals(Optional.of("test_near")), "the nearest placed way was not sold: " + way);
        Optional<String> other = WaysDown.nearest(h.getLevel(), new BlockPos(40_000, marker + 1, 40_000)).map(WaysDown.Way::kind);
        h.assertFalse(other.filter(k -> k.startsWith("test_")).isPresent(), "a source answered where it places nothing: " + other);
        h.succeed();
    }

    /**
     * #2772: Thanok's lift and the Rising's hatch, marked once when built or opened ({@code KnownWays}), are sold by a
     * guide near each, and not past their reach. Far off the globe, so the world's own ways don't answer.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aBuiltLiftAndAnOpenedHatchAreSold(GameTestHelper h) {
        ResourceLocation dim = h.getLevel().dimension().location();
        int off = h.getLevel().getRandom().nextInt(1_000);
        Descents.Way lift = new Descents.Way("thanok_lift", dim, new BlockPos(70_000 + off, 90, 70_000));
        Descents.Way hatch = new Descents.Way("rising", dim, new BlockPos(70_000 + off, -55, 80_000));
        KnownWays.mark(lift);
        KnownWays.mark(hatch);
        KnownWays.mark(lift);
        Optional<String> atMines = WaysDown.nearest(h.getLevel(), lift.at().offset(200, 0, 0)).map(WaysDown.Way::kind);
        Optional<String> atPole = WaysDown.nearest(h.getLevel(), hatch.at().offset(0, 120, -300)).map(WaysDown.Way::kind);
        Optional<WaysDown.Way> between = WaysDown.nearest(h.getLevel(), new BlockPos(70_000 + off, 64, 75_000));
        KnownWays.forget(h.getLevel().getServer(), lift);
        KnownWays.forget(h.getLevel().getServer(), hatch);
        h.assertTrue(atMines.equals(Optional.of("thanok_lift")), "a guide near the Mines did not sell the lift: " + atMines);
        h.assertTrue(atPole.equals(Optional.of("rising")), "a guide near the south pole did not sell the hatch: " + atPole);
        h.assertFalse(between.map(WaysDown.Way::kind).filter(k -> k.equals("thanok_lift") || k.equals("rising")).isPresent(),
                "a way 5,000 blocks off, past KnownWays' reach, was sold: " + between);
        h.succeed();
    }

    /** #2764: a hired guide stops at the way with you, then goes home after the pause. */
    @GameTest(template = "field", timeoutTicks = 40)
    public static void aHiredGuideStopsAtTheWayThenGoesHome(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        TownspersonEntity guide = CommonsRegistries.TOWNSPERSON.get().spawn(level, at, MobSpawnType.COMMAND);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
        BlockPos way = at.east(2);
        h.assertTrue(Escorts.start(p, guide, way, "exile_command.way.burrow"), "the guide would not set off");
        h.assertFalse(Escorts.start(p, guide, way, "exile_command.way.burrow"), "a guide took a second walk at once");
        Escorts.tick(level.getServer());
        h.assertTrue(state(h, guide).equals(Optional.of(Escort.State.THERE)), "standing at the way is not there: " + state(h, guide));
        for (int i = 0; i < Escort.PAUSE; i++) Escorts.tick(level.getServer());
        h.assertTrue(state(h, guide).isEmpty(), "the guide did not go home after the pause");
        h.succeed();
    }

    /** #2764: fall behind and the guide waits; catch up and they lead on; send them home and the walk ends. */
    @GameTest(template = "field", timeoutTicks = 40)
    public static void aHiredGuideWaitsWhenYouFallBehind(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        TownspersonEntity guide = CommonsRegistries.TOWNSPERSON.get().spawn(level, at, MobSpawnType.COMMAND);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(at.getX() + 30.5, at.getY(), at.getZ() + 0.5);
        h.assertTrue(Escorts.start(p, guide, at.east(60), "exile_command.way.burrow"), "the guide would not set off");
        Escorts.tick(level.getServer());
        h.assertTrue(state(h, guide).equals(Optional.of(Escort.State.WAIT)), "30 blocks behind, the guide did not wait: " + state(h, guide));
        p.moveTo(guide.getX() + 1, guide.getY(), guide.getZ());
        Escorts.tick(level.getServer());
        h.assertTrue(state(h, guide).equals(Optional.of(Escort.State.LEAD)), "caught up, the guide did not lead on: " + state(h, guide));
        h.assertTrue(Escorts.release(p, guide) && state(h, guide).isEmpty(), "sending the guide home did not end the walk");
        guide.discard();
        h.succeed();
    }

    private static Optional<Escort.State> state(GameTestHelper h, TownspersonEntity guide) {
        return Escorts.of(h.getLevel().getServer(), guide.getUUID()).map(j -> j.walk().state());
    }
}
