package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PastTest {
    @Test void picksOnlyEventsWithinLifeAtAnOriginOfTheSamePeople() {
        StoryWorld world = StorySitesTest.world(1);
        int found = 0;
        Set<Past.OriginKind> seenOrigins = EnumSet.noneOf(Past.OriginKind.class);
        Set<Past.BefellKind> seenBefells = EnumSet.noneOf(Past.BefellKind.class);
        for (Site site : world.s.sites()) {
            if (!site.settlement()) continue;
            for (int i = 0; i < 100; i++) {
                int age = 20 + i % 60;
                var fact = Past.pick(world, site.land(), site.builder(), age, new Random(i));
                if (fact.isEmpty()) continue;
                found++;
                Past.Facts f = fact.get();
                seenOrigins.add(f.originKind());
                seenBefells.add(f.befell());
                var origin = world.site(f.origin()).orElseThrow();
                var event = world.event(f.experienceEvent()).orElseThrow();
                assertEquals(site.builder(), origin.builder());
                assertTrue(origin.made().turn() <= world.turn() - age * StoryWorld.TURNS_A_YEAR);
                assertTrue(event.turn() >= world.turn() - age * StoryWorld.TURNS_A_YEAR);
                assertTrue(event.head().site().filter(origin.id()::equals).isPresent()
                        || event instanceof RealmEvent.SiteFell fall && fall.site().equals(origin.id()));
                assertTrue(origin.fell().map(fall -> event.turn() <= fall.by().turn()).orElse(true));
                assertTrue(world.event(f.originEvent()).isPresent());
                assertFalse(f.befell().traitLean().isEmpty());
                assertEquals(3, Math.abs(f.befell().memoryWeight()));
                assertFalse(f.line("Oakford", "").isEmpty());
            }
        }
        assertTrue(found >= 100, "seeded history supplies at least a hundred pasts");
        assertFalse(seenOrigins.isEmpty());
        assertFalse(seenBefells.isEmpty());
        assertEquals(20, Past.ageYears(0));
        assertTrue(Past.ageYears(168) >= 60);
    }
}
