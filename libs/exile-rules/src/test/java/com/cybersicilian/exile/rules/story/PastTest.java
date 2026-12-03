package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Site;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PastTest {
    @Test void picksOnlyEventsWithinLifeAtAnOriginOfTheSamePeople() {
        StoryWorld world = StorySitesTest.world(1);
        int found = 0;
        for (Site site : world.s.sites()) {
            if (!site.settlement()) continue;
            for (int i = 0; i < 100; i++) {
                int age = 20 + i % 60;
                var fact = Past.pick(world, site.land(), site.builder(), age, new Random(i));
                if (fact.isEmpty()) continue;
                found++;
                var origin = world.site(fact.get().origin()).orElseThrow();
                var event = world.event(fact.get().experienceEvent()).orElseThrow();
                assertEquals(site.builder(), origin.builder());
                assertTrue(origin.made().turn() <= world.turn() - age * StoryWorld.TURNS_A_YEAR);
                assertTrue(event.turn() >= world.turn() - age * StoryWorld.TURNS_A_YEAR);
                assertEquals(origin.id(), event.head().site().orElseThrow());
                assertTrue(world.event(fact.get().originEvent()).isPresent());
            }
        }
        assertTrue(found >= 100, "seeded history supplies at least a hundred pasts");
    }
}
