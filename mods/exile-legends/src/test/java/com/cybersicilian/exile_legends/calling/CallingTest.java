package com.cybersicilian.exile_legends.calling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CallingTest {
    private static final CallingRules.NeedPool POOL = new CallingRules.NeedPool(
            List.of(new CallingRules.NeedEntry("minecraft:iron_ingot", 8, 16),
                    new CallingRules.NeedEntry("#minecraft:logs", 16, 16),
                    new CallingRules.NeedEntry("minecraft:coal", 8, 12),
                    new CallingRules.NeedEntry("minecraft:leather", 4, 6),
                    new CallingRules.NeedEntry("minecraft:gold_ingot", 2, 4)),
            List.of(new CallingRules.NeedEntry("minecraft:diamond", 1, 1)));

    /** #172: grief from a failed calling is a mood offset that lasts GRIEF_DAYS, then ends. */
    @Test
    void griefLastsItsDaysThenEnds() {
        assertEquals(0, CallingRules.griefOffset(null, 10));
        assertEquals(CallingRules.GRIEF, CallingRules.griefOffset(10L + CallingRules.GRIEF_DAYS, 10));
        assertEquals(CallingRules.GRIEF, CallingRules.griefOffset(10L + CallingRules.GRIEF_DAYS, 10 + CallingRules.GRIEF_DAYS - 1));
        assertEquals(0, CallingRules.griefOffset(10L + CallingRules.GRIEF_DAYS, 10 + CallingRules.GRIEF_DAYS));
    }

    @Test
    void onlyHighCraftSkillIsCalled() {
        CallingRules.Candidate low = new CallingRules.Candidate(UUID.randomUUID(), UUID.randomUUID(), Map.of("smithing", 20));
        CallingRules.Candidate high = new CallingRules.Candidate(UUID.randomUUID(), UUID.randomUUID(),
                Map.of("smithing", 45, "tailoring", 60, "farming", 99));
        assertEquals(Optional.empty(), low.bestCraft(CallingRules.MIN_LEVEL));
        assertEquals(Optional.of("tailoring"), high.bestCraft(CallingRules.MIN_LEVEL));
        Random rng = new Random(2);
        Optional<CallingRules.Candidate> hit = Optional.empty();
        for (int day = 0; day < 2000 && hit.isEmpty(); day++) {
            hit = CallingRules.callTownsperson(List.of(low, high), Set.of(), 0, rng);
        }
        assertEquals(high.id(), hit.orElseThrow().id());
        assertEquals(Optional.empty(), CallingRules.callTownsperson(List.of(high), Set.of(), CallingRules.MAX_OPEN, rng));
        assertEquals(Optional.empty(), CallingRules.callTownsperson(List.of(high), Set.of(high.town()), 0, new Random(0) {
            @Override
            public double nextDouble() {
                return 0;
            }
        }));
    }

    @Test
    void needListHasThreeToFiveWithOneRare() {
        Random rng = new Random(4);
        for (int i = 0; i < 50; i++) {
            List<Calling.Need> needs = CallingRules.needs(POOL, rng);
            assertTrue(needs.size() >= 3 && needs.size() <= 5, "size " + needs.size());
            assertEquals(1, needs.stream().filter(n -> n.rare).count());
            assertTrue(needs.get(needs.size() - 1).rare);
            assertEquals(needs.size(), needs.stream().map(n -> n.what).distinct().count());
        }
    }

    @Test
    void deliveriesFillTheListAndDeadlinePasses() {
        Calling c = new Calling(UUID.randomUUID(), UUID.randomUUID(), false, UUID.randomUUID(), "Mara", "smithing", 10);
        c.needs.add(new Calling.Need("minecraft:iron_ingot", 8, false));
        c.needs.add(new Calling.Need("minecraft:diamond", 1, true));
        UUID helper = UUID.randomUUID();
        assertEquals(5, c.deliver(0, 5, helper));
        assertEquals(3, c.deliver(0, 64, helper), "takes only what is missing");
        assertFalse(c.complete());
        assertEquals(1, c.deliver(1, 1, null));
        assertTrue(c.complete());
        assertEquals(List.of(helper), c.helpers);
        assertFalse(c.late(17));
        assertTrue(c.late(18));
    }

    @Test
    void relicDepictsARecentMajorScene() {
        List<RelicForge.Scene> scenes = List.of(
                new RelicForge.Scene(1, "In the first spring, Copper Ridge was founded.", "town_founded", true, 0),
                new RelicForge.Scene(2, "a traveler came", "traveler_arrived", false, 3),
                new RelicForge.Scene(3, "In the first summer, Mara brought down the Tolling Ring.", "boss_slain", true, 30));
        Random rng = new Random(7);
        for (int i = 0; i < 20; i++) {
            RelicForge.Scene s = RelicForge.scene(scenes, rng).orElseThrow();
            assertTrue(s.major());
        }
        RelicForge.Plan p = RelicForge.plan(List.of(new CallingRules.TraitEntry("lightbearer", List.of("minecraft:lantern")),
                        new CallingRules.TraitEntry("empty", List.of())),
                List.of("The Ember Vow of {place}"), "Copper Ridge", scenes, rng);
        assertEquals("lightbearer", p.trait());
        assertEquals("minecraft:lantern", p.base());
        assertEquals("The Ember Vow of Copper Ridge", p.name());
        assertTrue(p.entryId() == 1 || p.entryId() == 3);
        assertEquals(Optional.empty(), RelicForge.scene(List.of(), rng));
    }
}
