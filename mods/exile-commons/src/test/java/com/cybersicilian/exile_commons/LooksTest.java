package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.TownNames;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Townsfolk looks (the generated table), the day plan, the watch, and the names of towns founded from villages. */
class LooksTest {
    private static Looks table() throws Exception {
        try (var in = LooksTest.class.getResourceAsStream("/assets/exile_commons/exile_looks/townsfolk.json")) {
            return Looks.parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        }
    }

    @Test
    void aPersonAlwaysLooksTheSameAndTheirBuildMatchesTheirSex() throws Exception {
        Looks looks = table();
        Random r = new Random(7);
        int female = 0;
        for (int i = 0; i < 400; i++) {
            UUID id = new UUID(r.nextLong(), r.nextLong());
            Looks.Look a = looks.pick(id, "farmer"), b = looks.pick(id, "farmer");
            assertEquals(a, b);
            assertTrue(a.body().isPresent() && a.hair().isPresent() && a.outfit().isPresent());
            String sex = a.female() ? "_female" : "_male";
            assertTrue(a.body().get().endsWith(sex + ".png"), a.body().get());
            assertEquals(a.female(), a.outfit().get().endsWith("_slim.png"));
            if (a.female()) {
                female++;
                assertFalse(a.hair().get().endsWith("beard.png"), "no beards on women");
            }
        }
        assertTrue(female > 150 && female < 250, "about half are women: " + female);
    }

    @Test
    void commonFolkWearCommonClothesAndUnknownTradesFallBackToThem() throws Exception {
        Looks looks = table();
        UUID id = UUID.randomUUID();
        assertTrue(looks.pick(id, "").outfit().get().contains("commoner_"));
        assertEquals(looks.pick(id, ""), looks.pick(id, "no_such_trade"));
        assertTrue(looks.pick(id, "smith").outfit().get().contains("smith"));
    }

    @Test
    void villageTypesAddTheirAccentAndPlainsVillagesNone() throws Exception {
        Looks looks = table();
        UUID id = UUID.randomUUID();
        assertTrue(looks.pick(id, "farmer", "desert").accent().get().contains("headscarf"));
        assertTrue(looks.pick(id, "", "snow").accent().get().contains("fur_collar"));
        assertTrue(looks.pick(id, "smith", "savanna").accent().get().contains("straw_hat"));
        assertTrue(looks.pick(id, "farmer", "plains").accent().isEmpty());
        assertTrue(looks.pick(id, "farmer").accent().isEmpty());
        Looks.Look desert = looks.pick(id, "farmer", "desert"), plain = looks.pick(id, "farmer");
        assertEquals(plain.outfit(), desert.outfit(), "the accent goes over the trade's outfit, never instead of it");
        assertEquals(plain.body(), desert.body());
    }

    @Test
    void tablesMergeSoAnotherModCanAddOutfits() throws Exception {
        Looks more = Looks.parse(JsonParser.parseString(
                "{\"outfits\": {\"merchant\": [{\"texture\": \"x:a.png\", \"slim\": \"x:a_slim.png\"}]}}").getAsJsonObject());
        Looks merged = table().merge(more);
        assertTrue(merged.pick(UUID.randomUUID(), "merchant").outfit().get().startsWith("x:a"));
        assertEquals(table().bodies().size(), merged.bodies().size());
    }

    @Test
    void theDayRunsWorkThenMarketThenBed() {
        assertEquals(DayPlan.Phase.WORK, DayPlan.at(4000, 0));
        assertEquals(DayPlan.Phase.MARKET, DayPlan.at(10000, 0));
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(18000, 0));
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(18000 + 24000 * 5, 0));
        assertEquals(DayPlan.Phase.WAKE, DayPlan.at(500, 0));
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(12400, -200), "an early sleeper is abed before the bell");
        Set<Integer> offsets = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            int o = DayPlan.offset(UUID.randomUUID());
            assertTrue(Math.abs(o) <= DayPlan.MAX_OFFSET);
            offsets.add(o);
        }
        assertTrue(offsets.size() > 30, "people keep different hours");
    }

    @Test
    void foundedTownsGetFreshSettlerNames() {
        // Exile Core's Settler place names (docs/naming.md), as its jar carries them in game.
        Peoples peoples = Peoples.load(Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming"));
        List<String> taken = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            String name = TownNames.pick(peoples, i * 31L, taken);
            assertFalse(taken.contains(name), name);
            assertTrue(Character.isUpperCase(name.charAt(0)));
            assertFalse(name.startsWith("New "), "ran out of fresh names at " + i + ": " + name);
            taken.add(name);
        }
        assertEquals(TownNames.pick(peoples, 42, List.of()), TownNames.pick(peoples, 42, List.of()));
        assertNotEquals(TownNames.pick(peoples, 42, List.of()), TownNames.pick(peoples, 43, List.of()));
        // Without naming data the town is still named; a name already taken is made new.
        assertEquals("Newstead", TownNames.pick(Peoples.EMPTY, 7, List.of()));
        assertEquals("New Newstead", TownNames.pick(Peoples.EMPTY, 7, List.of("newstead")));
        assertEquals("New Newstead 2", TownNames.pick(Peoples.EMPTY, 7, List.of("Newstead", "New Newstead")));
    }

    @Test
    void townsKeepAWatchDraftingTheJoblessFirst() {
        assertEquals(0, Duties.guardsWanted(3, 0));
        assertEquals(1, Duties.guardsWanted(4, 0));
        assertEquals(2, Duties.guardsWanted(16, 0));
        assertEquals(3, Duties.guardsWanted(4, 1));
        Settlement s = new Settlement(UUID.randomUUID(), "Watch", 0);
        for (int i = 0; i < 9; i++) {
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = i < 8 ? "farmer" : null;
            s.people.add(p);
        }
        s.keepWatch();
        assertEquals(1, s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count());
        assertEquals(Duties.GUARD, s.people.get(8).profession, "the jobless one takes the watch");
        s.rooms.put(RoomType.GUARDHOUSE, 1);
        s.keepWatch();
        assertEquals(3, s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count());
        s.rooms.remove(RoomType.GUARDHOUSE);
        s.keepWatch();
        assertEquals(1, s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count(), "stood down");
    }

    @Test
    void everyVanillaTradeHasAnOutfit() throws Exception {
        Looks looks = table();
        for (String trade : List.of("farmer", "fisher", "shepherd", "butcher", "tailor", "cartographer", "cleric",
                "fletcher", "toolsmith", "armorer", "weaponsmith", "mason", "scribe", "guard")) {
            assertTrue(looks.outfits().containsKey(trade), trade);
        }
    }
}
