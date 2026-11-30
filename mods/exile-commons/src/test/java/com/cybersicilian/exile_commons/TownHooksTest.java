package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.MoodModifiers;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The hooks other mods use: mood offsets, town events, and the burial room types. */
class TownHooksTest {
    /** #172: someone a mod marks away (a maker answering a calling) produces nothing that day. */
    @Test
    void someoneAwayProducesNothing() {
        Settlement s = new Settlement(UUID.randomUUID(), "Away", 0);
        s.rooms.put(RoomType.FARMHOUSE, 1);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        p.profession = "farmer";
        s.people.add(p);
        Set<UUID> away = new java.util.HashSet<>();
        Absences.register((town, person) -> town == s && away.contains(person.id));
        assertTrue(s.step(CommodityRegistry.defaults(), Profession.defaults(), UUID::randomUUID).produced().getOrDefault("grain", 0.0) > 0);
        away.add(p.id);
        assertEquals(0.0, s.step(CommodityRegistry.defaults(), Profession.defaults(), UUID::randomUUID).produced().getOrDefault("grain", 0.0));
    }

    @Test
    void moodModifiersAreClampedAndEventsFire() {
        Settlement s = new Settlement(UUID.randomUUID(), "Hooks", 0);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        s.people.add(p);
        double before = p.needs.mood();
        // Registered for this test's settlement only, so other tests in the run are unaffected.
        MoodModifiers.register((town, person) -> town == s ? 100 : 0);
        List<String> heard = new ArrayList<>();
        TownEvents.register(new TownEvents.Listener() {
            @Override
            public void dayStepped(Settlement town, Settlement.DayReport report) {
                if (town == s) heard.add("day");
            }
        });
        s.step(CommodityRegistry.defaults(), Profession.defaults(), UUID::randomUUID);
        assertEquals(MoodModifiers.MAX, p.needs.modifier, 1e-9);
        assertEquals(List.of("day"), heard);
        assertTrue(p.needs.mood() > before - 30, "the offset lifts mood");
    }

    private static RoomSummary room(Map<String, Integer> furniture, Map<String, Integer> materials, int light) {
        return new RoomSummary(40, furniture, Map.of(), materials, Set.of(), light, 0, 1, 0);
    }

    @Test
    void gravesAndTombs() {
        assertEquals(RoomType.GRAVE, RoomTypeRules.classify(room(Map.of("coffin", 1, "headstone", 1, "candle", 2),
                Map.of("oak_planks", 30), 8)).best());
        assertEquals(RoomType.TOMB, RoomTypeRules.classify(room(Map.of("coffin", 3, "headstone", 2),
                Map.of("stone_bricks", 40), 6)).best());
        assertNotEquals(RoomType.GRAVE, RoomTypeRules.classify(room(Map.of("coffin", 1, "headstone", 1),
                Map.of("oak_planks", 30), 0)).best(), "a grave keeps a light");
        assertNotEquals(RoomType.TOMB, RoomTypeRules.classify(room(Map.of("coffin", 3, "headstone", 1),
                Map.of("oak_planks", 40), 6)).best(), "a tomb is stone");
    }
}
