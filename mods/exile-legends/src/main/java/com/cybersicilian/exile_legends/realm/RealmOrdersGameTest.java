package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.RealmVersion;
import com.cybersicilian.exile.rules.realm.Tuning;
import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.CompanyHouse;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.SiegeOutcome;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CK3 realm orders from play (#2310): a player presses a forged claim into a war from the seat's map table folio,
 * and an NPC's signed plot against their house arrives as a signed warning letter whose reply queues {@code EXPOSE}
 * locally and through {@link SimService#deed(String, PlayerOrder)}.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RealmOrdersGameTest {
    private RealmOrdersGameTest() {}

    @GameTest(template = "empty", batch = "council_desks")
    public static void surveyDesksKeepTheirSidesAndAdmitTheCouncilAtTheTop(GameTestHelper h) {
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        int tested = 0;
        for (var entry : blocks.getTagOrEmpty(com.cybersicilian.exile_core.world.TableSides.MAP.tables())) {
            var desk = entry.value().defaultBlockState();
            h.assertTrue(CouncilDesk.hosts(desk), "the Council should remain open at " + desk);
            for (var face : net.minecraft.core.Direction.values()) {
                h.assertTrue(CouncilDesk.opens(desk, face) == (face == net.minecraft.core.Direction.UP),
                        "only the top should admit the Council at " + desk + " on " + face);
            }
            tested++;
        }
        if (blocks.containsKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("handcrafted", "oak_desk")))
            h.assertTrue(tested > 0, "the pack needs a craftable desk");
        h.assertTrue(!CouncilDesk.hosts(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()), "removed desk");
        h.assertTrue(CouncilDesk.hosts(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE.defaultBlockState()),
                "old saves keep their Council tables");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "realm_orders")
    public static void mapTablePressesForgedClaimAndPlotArrivesAsAnswerableLetter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = FakePlayerFactory.get(level,
                new GameProfile(UUID.randomUUID(), "exile_realm_order_test"));
        String charId = Characters.id(player).toString();

        var people = RealmPeoples.INSTANCE.peoples().stream()
                .filter(c -> c.culture().landed() && c.culture().aggression() > 0).findFirst().orElseThrow();
        Ids.CultureId culture = people.culture().id();
        var cultures = new TreeMap<Ids.CultureId, com.cybersicilian.exile.rules.realm.people.Culture>();
        cultures.put(culture, people.named(PeopleNames.peoples(), 1));
        var config = new TurnConfig(RealmVersion.CURRENT, 1, cultures, Tuning.DEFAULTS);
        Ids.HouseId playerHouse = new Ids.HouseId(10);
        Ids.HouseId rivalHouse = new Ids.HouseId(20);
        Ids.PersonId playerPerson = new Ids.PersonId(101);
        Ids.PersonId rivalPerson = new Ids.PersonId(201);
        Ids.HoldingId playerBarony = new Ids.HoldingId(100);
        Ids.HoldingId rivalBarony = new Ids.HoldingId(200);
        Ids.PlotId plotId = new Ids.PlotId(300);

        House hPlayer = new House(playerHouse, culture, "house.oakward", 1L, true, 1, 0);
        House hRival = new House(rivalHouse, culture, "house.ironfen", 2L, false, 1, 0);
        Person pPlayer = new Person(playerPerson, playerHouse, "Aldo", 1, 1, 0, Person.Sex.MALE,
                Optional.empty(), Optional.empty(), Optional.empty(), Set.of(), List.of(), Optional.empty());
        Person pRival = new Person(rivalPerson, rivalHouse, "Maren", 1, 1, 0, Person.Sex.FEMALE,
                Optional.empty(), Optional.empty(), Optional.empty(), Set.of(), List.of(), Optional.empty());
        Holding gPlayer = new Holding(playerBarony, Rank.BARONY, List.of(new Ids.LandId(1)), Optional.empty(),
                Optional.of(playerPerson), culture, 0, 0, 100, 100, true, 0);
        Holding gRival = new Holding(rivalBarony, Rank.BARONY, List.of(new Ids.LandId(2)), Optional.empty(),
                Optional.of(rivalPerson), culture, 0, 0, 100, 100, false, 0);
        Claim forged = new Claim(playerHouse, rivalBarony, Claim.Kind.FORGED, 60, 10, Cause.GENESIS);
        Plot plot = new Plot(plotId, Plot.Kind.MURDER, Plot.Method.KNIFE, Plot.Motive.GRUDGE,
                rivalPerson, rivalHouse, playerHouse, Optional.of(playerPerson), Optional.empty(),
                10, 14, Optional.of(Plot.Sign.WARNING_LETTER), 12, 0, Cause.GENESIS);

        RealmState state = new RealmState(1, 12, 400,
                List.of(gPlayer, gRival), List.of(hPlayer, hRival), List.of(pPlayer, pRival),
                List.of(), List.of(forged), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(plot),
                new DeJure(new TreeMap<>(), new TreeMap<>()),
                List.of(new Seat(charId, playerPerson)), List.of(new CompanyHouse("c:" + charId, playerHouse)));

        List<PlayerOrder> sent = new ArrayList<>();
        SimService previous = ExileServices.sim();
        ExileServices.installSim(new RecordingSim(state, sent));
        CouncilRegister prior = RealmOrders.swapForTest(new CouncilRegister());
        try {
            var a = new Ids.LandId(1);
            var b = new Ids.LandId(2);
            var lands = List.of(new Land(a, "moor", "Moor", 1, "plain", 40, List.of(b), List.of()),
                    new Land(b, "vale", "Vale", 1, "plain", 40, List.of(a), List.of()));
            var company = new CompanyView("c:" + charId, Optional.of(a),
                    List.of(new CompanyView.Member(charId, Person.Sex.MALE, true)));
            var w = new WorldView(lands, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(company));
            var ix = new Index(state, w, Geo.of(lands), config);
            var book = new CouncilFolio("Test", state.turn());
            new CouncilPolitics(player, book, ix, playerHouse, company).write();
            var declare = new CouncilFolio.Decree(new PlayerOrder(playerHouse, PlayerOrder.Kind.DECLARE, 200));
            var decision = book.rows(Tab.TITLES).stream().filter(e -> declare.equals(e.action())).findFirst().orElseThrow();
            h.assertTrue(CouncilDesk.permits(decision, 12, book, Tab.TITLES, true), "review the forged claim");
            h.assertTrue(!CouncilDesk.permits(decision, 11, book, Tab.TITLES, true), "previous season must not sign");
            h.assertTrue(!CouncilDesk.permits(decision, 12, book, Tab.TOWNS, true), "wrong section must not sign");
            h.assertTrue(sent.isEmpty(), "opening the Council must have no side effects");
            h.assertTrue(CouncilDesk.sign(player, decision), "DECLARE order should submit");
            h.assertTrue(!CouncilDesk.sign(player, decision) && sent.size() == 1, "duplicate signature must be harmless");
            var saved = RealmOrders.register().save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            RealmOrders.swapForTest(CouncilRegister.load(saved, level.registryAccess()));
            h.assertTrue(!CouncilDesk.sign(player, decision) && sent.size() == 1, "reopening cannot resend");
            h.assertTrue(sent.contains(new PlayerOrder(playerHouse, PlayerOrder.Kind.DECLARE, 200)),
                    "SimService.deed should receive DECLARE order");
            h.assertTrue(RealmOrders.queued(playerHouse).contains(new PlayerOrder(playerHouse, PlayerOrder.Kind.DECLARE, 200)),
                    "local WorldView orders queue should retain DECLARE order");

            // 3. NPC plot signs -> arrives as a signed warning letter with clickable EXPOSE 300.
            h.assertFalse(RealmLetters.carries(player, PlayerOrder.Kind.EXPOSE, 300),
                    "the command alone cannot open a remote decision");
            RealmLetters.deliverPlotWarning(player, state, plot, Plot.Sign.WARNING_LETTER);
            h.assertFalse(RealmLetters.carries(player, PlayerOrder.Kind.EXPOSE, 301),
                    "a letter cannot answer a different plot");
            h.assertTrue(RealmLetters.carries(player, PlayerOrder.Kind.EXPOSE, 300),
                    "signed plot warning letter should carry clickable EXPOSE reply for plot 300");

            // 4. Answer letter -> sends EXPOSE 300 order.
            var expose = new CouncilFolio.Decree(new PlayerOrder(playerHouse, PlayerOrder.Kind.EXPOSE, 300));
            var reply = book.rows(Tab.COURT).stream().filter(e -> expose.equals(e.action())).findFirst().orElseThrow();
            h.assertTrue(CouncilDesk.sign(player, reply)
                            && sent.contains(new PlayerOrder(playerHouse, PlayerOrder.Kind.EXPOSE, 300)),
                    "answering plot letter should dispatch EXPOSE order to SimService");
            h.succeed();
        } finally {
            RealmOrders.swapForTest(prior);
            ExileServices.installSim(previous);
        }
    }

    private record RecordingSim(RealmState state, List<PlayerOrder> deeds) implements SimService {
        @Override public Status status() { return new Status(State.LIVE, state.turn(), state.turn(), ""); }
        @Override public void make(Spec spec) {}
        @Override public Optional<RealmState> records() { return Optional.of(state); }
        @Override public void deed(String id, PlayerOrder order) { deeds.add(order); }
        @Override public void deed(String id, SiegeOutcome siege) {}
        @Override public void turn(Optional<Report> report) {}
        @Override public int turn() { return state.turn(); }
        @Override public CompletableFuture<List<Past>> look(int from, int to) {
            return CompletableFuture.completedFuture(List.of());
        }
    }
}
