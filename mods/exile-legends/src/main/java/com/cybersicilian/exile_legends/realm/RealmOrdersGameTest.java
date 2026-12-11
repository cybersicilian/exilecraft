package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Claim;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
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

    @GameTest(template = "empty", batch = "realm_orders")
    public static void mapTablePressesForgedClaimAndPlotArrivesAsAnswerableLetter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = FakePlayerFactory.get(level,
                new GameProfile(UUID.randomUUID(), "exile_realm_order_test"));
        String charId = Characters.id(player).toString();

        Ids.CultureId culture = new Ids.CultureId("stone");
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
                List.of(new Seat(charId, playerPerson)), List.of());

        List<PlayerOrder> sent = new ArrayList<>();
        SimService previous = ExileServices.sim();
        ExileServices.installSim(new RecordingSim(state, sent));
        RealmOrders.clearTurn();
        try {
            // 1. Open map table folio -> contains clickable DECLARE 200 for the forged claim.
            h.assertTrue(RealmOrders.openMapTable(player), "seated player should open Council Map Folio");
            h.assertTrue(inventoryHasCommand(player, "/exile_realm_order declare 200"),
                    "map table folio should include clickable DECLARE for forged claim on holding 200");

            // 2. Press forged claim into war -> queues PlayerOrder(DECLARE, 200) locally and in SimService.
            Optional<PlayerOrder> declared = RealmOrders.submit(player, PlayerOrder.Kind.DECLARE, 200);
            h.assertTrue(declared.isPresent(), "DECLARE order should submit");
            h.assertTrue(sent.contains(new PlayerOrder(playerHouse, PlayerOrder.Kind.DECLARE, 200)),
                    "SimService.deed should receive DECLARE order");
            h.assertTrue(RealmOrders.queued(playerHouse).contains(new PlayerOrder(playerHouse, PlayerOrder.Kind.DECLARE, 200)),
                    "local WorldView orders queue should retain DECLARE order");

            // 3. NPC plot signs -> arrives as a signed warning letter with clickable EXPOSE 300.
            RealmLetters.deliverPlotWarning(player, state, plot, Plot.Sign.WARNING_LETTER);
            h.assertTrue(inventoryHasCommand(player, "/exile_realm_order expose 300"),
                    "signed plot warning letter should carry clickable EXPOSE reply for plot 300");

            // 4. Answer letter -> sends EXPOSE 300 order.
            Optional<PlayerOrder> exposed = RealmOrders.submit(player, PlayerOrder.Kind.EXPOSE, 300);
            h.assertTrue(exposed.isPresent()
                            && sent.contains(new PlayerOrder(playerHouse, PlayerOrder.Kind.EXPOSE, 300)),
                    "answering plot letter should dispatch EXPOSE order to SimService");
            h.succeed();
        } finally {
            RealmOrders.clearTurn();
            ExileServices.installSim(previous);
        }
    }

    private static boolean inventoryHasCommand(ServerPlayer player, String command) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.is(Items.WRITTEN_BOOK)) continue;
            WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (content == null) continue;
            for (Filterable<Component> page : content.pages()) {
                if (hasClickCommand(page.raw(), command)) return true;
            }
        }
        return false;
    }

    private static boolean hasClickCommand(Component c, String command) {
        ClickEvent click = c.getStyle().getClickEvent();
        if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND && command.equals(click.getValue())) {
            return true;
        }
        for (Component sib : c.getSiblings()) {
            if (hasClickCommand(sib, command)) return true;
        }
        return false;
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
