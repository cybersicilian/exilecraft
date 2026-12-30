package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomCatalog;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Festivals;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.RoomVerbs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The verbs each data room opens for townsfolk (#3198), read from room_types.json and acted out in the town's books. */
class RoomVerbsTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    private static final Map<String, Profession> JOBS = Profession.defaults();

    private static Settlement town(String... trades) {
        Settlement s = new Settlement(UUID.randomUUID(), "Verb Test", 1_000);
        for (String trade : trades) {
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = trade;
            s.people.add(p);
        }
        return s;
    }

    @Test
    void everyVerbSaysWhatItDoesWithTradesAndGoodsTheEconomyKnows() throws Exception {
        var goods = new JsonObject();
        var trades = new JsonObject();
        for (String file : new String[]{"defaults", "workshops"}) {
            try (var in = RoomVerbsTest.class.getResourceAsStream("/data/exile_commons/exile/economy/" + file + ".json")) {
                var economy = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                economy.getAsJsonObject("commodities").entrySet().forEach(e -> goods.add(e.getKey(), e.getValue()));
                if (economy.has("professions"))
                    economy.getAsJsonObject("professions").entrySet().forEach(e -> trades.add(e.getKey(), e.getValue()));
            }
        }
        for (RoomType t : RoomCatalog.types()) {
            for (RoomCatalog.Unlock u : RoomCatalog.get(t).unlocks()) {
                String where = t + " " + u.verb();
                switch (u.does()) {
                    case YIELD -> {
                        assertTrue(trades.has(u.trade()), where + ": trade " + u.trade());
                        assertTrue(u.amount() > 1, where + " makes more");
                    }
                    case MAKE -> {
                        assertTrue(trades.has(u.trade()), where + ": trade " + u.trade());
                        assertTrue(goods.has(u.good()), where + ": good " + u.good());
                        assertFalse(u.from().isEmpty(), where + " makes from something");
                        u.from().keySet().forEach(g -> assertTrue(goods.has(g), where + ": input " + g));
                    }
                    case KEEP -> {
                        assertTrue(u.good().equals("*") || goods.has(u.good()), where + ": good " + u.good());
                        assertTrue(u.amount() > 0 && u.amount() < 1, where + " spoils slower");
                    }
                    case COMMUNITY, FESTIVAL, SAFETY, COIN, GUARDS, TEACH -> assertTrue(u.amount() > 0, where);
                    case ERRANDS -> assertTrue(u.amount() > 1, where);
                    case MOURN -> assertTrue(u.amount() >= 0 && u.amount() < 1, where);
                    case LODGE, FEAST, TOOLS, COUNTS_AS -> { }
                }
            }
        }
    }

    @Test
    void aVerbWaitsForItsWhoButAPlaceDoesNot() {
        Settlement s = town("cook");
        s.rooms.put(RoomType.GRANARY, 1);
        assertEquals(1, RoomVerbs.spoilFactor(s, "grain"), 1e-9, "no farmer keeps seed yet");
        s.people.get(0).profession = "farmer";
        assertEquals(0.25, RoomVerbs.spoilFactor(s, "grain"), 1e-9, "a farmer keeps seed in the granary");
        assertEquals(1, RoomVerbs.spoilFactor(s, "meat"), 1e-9, "only seed");

        Settlement hall = town();
        hall.people.add(new Townsperson(UUID.randomUUID(), null));
        hall.rooms.put(RoomType.FEAST_HALL, 1);
        assertTrue(RoomVerbs.feast(hall), "a feast hall is somewhere to feast with or without a cook");
        assertTrue(RoomVerbs.lodges(RoomType.BUNKROOM));
        assertFalse(RoomVerbs.lodges(RoomType.BEDROOM));
    }

    @Test
    void tradesRaiseYieldAndRoomsMakeGoods() {
        Settlement s = town("miner", "miner", "miner");
        assertEquals(1, RoomVerbs.yieldFactor(s, "woodcutter"), 1e-9);
        s.rooms.put(RoomType.STAMP_MILL, 1);
        s.market.setStock("ore", 10);
        Map<String, Double> made = RoomVerbs.work(s, GOODS, JOBS);
        double gems = 2 * 0.05;   // one stamp mill seats two of the three miners
        assertEquals(gems, made.getOrDefault("gems", 0.0), 1e-9);
        assertEquals(gems, s.market.stock("gems"), 1e-9);
        assertEquals(10 - gems, s.market.stock("ore"), 1e-9, "crushed from the town's ore");

        Settlement mill = town("woodcutter");
        mill.rooms.put(RoomType.SAWMILL, 1);
        assertEquals(1.5, RoomVerbs.yieldFactor(mill, "woodcutter"), 1e-9);
    }

    @Test
    void theWatchMustersAndTheTownFeelsSafer() {
        Settlement s = town("farmer", "farmer", "farmer", "farmer", "farmer", "farmer", "farmer", Duties.GUARD);
        s.rooms.put(RoomType.BARRACKS, 1);
        s.rooms.put(RoomType.ARMOURY, 1);
        assertEquals(1, RoomVerbs.extraGuards(s));
        assertEquals(5, RoomVerbs.safety(s), 1e-9, "the armoury arms the watch");
        s.rooms.put(RoomType.OSSUARY, 1);
        assertEquals(5, RoomVerbs.safety(s), 1e-9, "no hexer, no sentries");
    }

    @Test
    void restAndFeastsLiftCommunityWithinTheirCaps() {
        Settlement s = town("cleric");
        s.rooms.put(RoomType.PARLOUR, 1);
        s.rooms.put(RoomType.MUSIC_ROOM, 2);
        s.rooms.put(RoomType.CHAPEL, 1);
        s.rooms.put(RoomType.BATHHOUSE, 1);
        assertEquals(RoomVerbs.COMMUNITY_CAP, RoomVerbs.community(s), 1e-9, "3 + 3 + 4 + 3, capped; two music rooms count once");
        s.rooms.put(RoomType.DANCE_HALL, 1);
        s.community = 50;
        Festivals.lift(s);
        assertEquals(50 + Festivals.LIFT + 5, s.community, 1e-9, "dances on festival night");
    }

    @Test
    void theSchoolhouseTeachesAndTheMortuaryConsoles() {
        Settlement s = town("scribe", "farmer");
        s.rooms.put(RoomType.SCHOOLHOUSE, 1);
        RoomVerbs.work(s, GOODS, JOBS);
        assertEquals(10, s.people.get(1).level("farming"));
        s.rooms.put(RoomType.MORTUARY, 1);
        s.people.get(0).profession = "cleric";
        double before = s.safety;
        s.mourn();
        assertEquals(before - Settlement.SAFETY_PER_DEATH * 0.5, s.safety, 1e-9);
    }

    @Test
    void economySnapshotCarriesOpenRoomVerbsForTheDatabase() {
        Settlement s = town("farmer", "woodcutter", "miner", "miner", "miner", Duties.GUARD);
        s.rooms.put(RoomType.GRANARY, 1);
        s.rooms.put(RoomType.SAWMILL, 1);
        s.rooms.put(RoomType.STAMP_MILL, 1);
        s.rooms.put(RoomType.TOLL_HOUSE, 2);
        JsonObject snap = com.cybersicilian.exile_commons.economy.EconomyView.snapshot(
                "test", 1, 1.0, GOODS, JOBS,
                java.util.List.of(new com.cybersicilian.exile_commons.economy.EconomyView.Place(s, "minecraft:overworld", 0, 0)),
                java.util.List.of(), java.util.List.of());
        JsonObject town = snap.getAsJsonArray("towns").get(0).getAsJsonObject();
        assertTrue(town.has("roomVerbs"), "town snapshot should include open room verbs");
        JsonObject verbs = town.getAsJsonObject("roomVerbs");
        assertEquals(0.25, verbs.getAsJsonObject("keep").get("grain").getAsDouble(), 1e-9);
        assertEquals(1.5, verbs.getAsJsonObject("yield").get("woodcutter").getAsDouble(), 1e-9);
        assertEquals(12L, verbs.get("coin").getAsLong(), "two toll houses take 6 copper each");
        JsonObject make = verbs.getAsJsonArray("make").get(0).getAsJsonObject();
        assertEquals("miner", make.get("trade").getAsString());
        assertEquals("gems", make.get("good").getAsString());
        assertEquals(1, make.get("rooms").getAsInt());
        assertEquals(3, make.get("workers").getAsLong());
        assertEquals(0.05, make.get("amount").getAsDouble(), 1e-9);
        assertEquals(1.0, make.getAsJsonObject("from").get("ore").getAsDouble(), 1e-9);
    }
}
