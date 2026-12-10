package com.cybersicilian.exile_legends.relief;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.world.weather.WeatherEvents;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.reeve.Ask;
import com.cybersicilian.exile_legends.reeve.ReeveData;
import com.cybersicilian.exile_legends.reeve.ReeveHooks;
import com.cybersicilian.exile_legends.roads.RoadLinks;
import com.cybersicilian.exile_legends.roads.RoadPlanner;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A flood reaches a town through Core's weather events; relief brought to its board warms the town to the giver. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReliefGameTest {
    private static final GameProfile GIVER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000e11e"), "relief_test");

    private ReliefGameTest() {}

    @GameTest(template = "empty")
    public static void aFloodedTownAsksForReliefAndRemembersWhoBroughtIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos center = h.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town town = SettlementData.get(server).found(level, center, "Floodwick");
        Townsperson ada = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(ada);
        town.settlement.market.setStock("grain", 100);
        double safety = town.settlement.safety;

        WeatherEvents.fire(WeatherEvents.Kind.FLOOD_RISES, level, center, 1, 0);
        ReeveData data = ReeveData.get(server);
        List<Ask> relief = data.relief(town.settlement.id);
        if (relief.size() != 2) { h.fail("expected two relief asks, got " + relief.size()); return; }
        if (town.settlement.market.stock("grain") != 60) { h.fail("the flood should spoil 40 grain, left " + town.settlement.market.stock("grain")); return; }
        if (town.settlement.safety >= safety) { h.fail("a flood should cost the town safety"); return; }
        WeatherEvents.fire(WeatherEvents.Kind.FLOOD_RISES, level, center, 2, 0);
        if (data.relief(town.settlement.id).size() != 2) { h.fail("the same flood struck twice"); return; }

        Ask grain = relief.stream().filter(a -> a.commodity.equals("grain")).findFirst().orElseThrow();
        ServerPlayer giver = FakePlayerFactory.get(level, GIVER);
        int before = ada.relationship(Characters.id(giver));
        ItemStack wheat = new ItemStack(Items.WHEAT, 64);
        if (!ReeveHooks.deliver(level, center, giver, wheat)) { h.fail("the board refused wheat for grain relief"); return; }
        if (data.asks().contains(grain)) { h.fail("the grain relief should be met by 64 wheat (asked " + grain.amount + ")"); return; }
        int gain = ada.relationship(Characters.id(giver)) - before;
        if (gain != Relationship.Event.RELIEF.delta) { h.fail("relief should raise regard by " + Relationship.Event.RELIEF.delta + ", got " + gain); return; }
        boolean chronicled = ChronicleData.get(server).chronicle.all().stream()
                .anyMatch(e -> e.kind().equals("relief_brought") && e.args().getOrDefault("town", "").equals("Floodwick"));
        boolean struck = ChronicleData.get(server).chronicle.all().stream()
                .anyMatch(e -> e.kind().equals("disaster_flood") && e.args().getOrDefault("town", "").equals("Floodwick"));
        data.asks().removeIf(a -> a.town.equals(town.settlement.id));
        if (!struck) h.fail("the flood should be in the Chronicle");
        else if (!chronicled) h.fail("the relief should be in the Chronicle");
        else h.succeed();
    }

    /** #511: a struck town's neighbour on the road sends grain from its surplus, and the two towns now stand closer. */
    @GameTest(template = "empty")
    public static void aNeighbourOnTheRoadSendsAidAndTheTownsRememberIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData.Town struck = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Lowmere");
        SettlementData.Town friend = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)).east(400), "Highmere");
        struck.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        friend.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        struck.settlement.market.setStock("grain", 100);
        friend.settlement.market.setStock("grain", 1000);
        RoadLinks.Source before = RoadLinks.source;
        RoadLinks.source = data -> List.of(new RoadPlanner.LinkView(struck.settlement.id, friend.settlement.id, 400, "road", 64));
        try {
            if (!ReliefHooks.strike(server, struck, ReliefRules.Disaster.FLOOD, 1)) { h.fail("the flood did not strike"); return; }
            ReeveData data = ReeveData.get(server);
            Ask grain = data.relief(struck.settlement.id).stream().filter(a -> a.commodity.equals("grain")).findFirst().orElseThrow();
            data.asks().removeIf(a -> a.town.equals(struck.settlement.id));
            if (grain.delivered <= 0) { h.fail("the neighbour sent no grain"); return; }
            if (grain.delivered > grain.amount * ReliefRules.AID_CAP) { h.fail("aid filled more than half the ask: " + grain.delivered); return; }
            if (friend.settlement.market.stock("grain") != 1000 - grain.delivered) { h.fail("the aid should come out of the neighbour's stock"); return; }
            if (TownTies.get(server).standing(struck.settlement.id, friend.settlement.id) <= 0) { h.fail("the towns' standing should rise"); return; }
            h.succeed();
        } finally {
            RoadLinks.source = before;
        }
    }

    /** #555: a lost invasion sacks the town: 15% of every store taken, two relief asks up, the sack in the Chronicle. */
    @GameTest(template = "empty")
    public static void aSackedTownLosesAShareOfItsStoresAndAsksForRelief(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData.Town town = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Sackford");
        town.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        town.settlement.market.setStock("cloth", 2000);
        town.settlement.market.setStock("stone", 100);
        double safety = town.settlement.safety;
        if (!ReliefHooks.sacked(server, town)) { h.fail("the sack did not strike"); return; }
        ReeveData data = ReeveData.get(server);
        List<Ask> relief = data.relief(town.settlement.id);
        data.asks().removeIf(a -> a.town.equals(town.settlement.id));
        if (town.settlement.market.stock("cloth") != 1700) { h.fail("the sack should take 300 cloth, left " + town.settlement.market.stock("cloth")); return; }
        if (town.settlement.market.stock("stone") != 85) { h.fail("the sack should take 15 stone, left " + town.settlement.market.stock("stone")); return; }
        if (relief.size() != 2 || !relief.get(0).commodity.equals("cloth")) { h.fail("expected two relief asks, cloth first, got " + relief.size()); return; }
        if (town.settlement.safety != safety) { h.fail("the sack's safety is the invasion's, not its own"); return; }
        boolean chronicled = ChronicleData.get(server).chronicle.all().stream()
                .anyMatch(e -> e.kind().equals("disaster_sack") && e.args().getOrDefault("town", "").equals("Sackford"));
        if (!chronicled) h.fail("the sack should be in the Chronicle");
        else h.succeed();
    }

    /** #901: relief that lapses unmet lowers the struck town's standing with its road neighbour. */
    @GameTest(template = "empty")
    public static void lapsedReliefLowersStandingWithTheNeighbours(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData.Town struck = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Drywell");
        SettlementData.Town other = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)).east(400), "Farwell");
        RoadLinks.Source before = RoadLinks.source;
        RoadLinks.source = data -> List.of(new RoadPlanner.LinkView(struck.settlement.id, other.settlement.id, 400, "road", 64));
        try {
            long day = com.cybersicilian.exile_legends.folk.Towns.day(server);
            Ask ask = new Ask(ReeveData.get(server).newId(), struck.settlement.id, "grain", 20, day, day, "flood");
            int was = TownTies.get(server).standing(struck.settlement.id, other.settlement.id);
            ReliefHooks.closed(server, struck, ask, false);
            int now = TownTies.get(server).standing(struck.settlement.id, other.settlement.id);
            if (now != was - ReliefRules.LAPSE_STANDING) h.fail("standing should fall by " + ReliefRules.LAPSE_STANDING + ": " + was + " -> " + now);
            else h.succeed();
        } finally {
            RoadLinks.source = before;
        }
    }
}
