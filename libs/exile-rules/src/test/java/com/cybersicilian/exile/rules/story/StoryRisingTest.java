package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.story.delve.Restless.Risen;
import com.cybersicilian.exile.rules.story.delve.Rising;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The trial chambers' fight folded into the delve (Ian, 2026-12-10): over featured histories, every restless dead rises
 * once in its own room's wave, a bigger party brings nameless dead and never doubles a named one, and a delve whose dead
 * rise has one strongbox, in its hoard or its deepest risen room.
 */
class StoryRisingTest {
    private static final long[] SEEDS = {1, 2, 3};

    @Test
    void everyRestlessDeadRisesOnceInItsOwnRoom() {
        Director.Config cfg = Director.Config.defaults();
        int waves = 0, boxes = 0;
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Delve d : Delves.plan(w, cfg)) {
                List<Risen> risen = Restless.of(d, w);
                List<Rising.Wave> ws = Rising.waves(risen);
                Set<Risen> seen = new HashSet<>();
                for (Rising.Wave wave : ws) {
                    assertFalse(wave.named().isEmpty(), "a wave has its dead: " + d.site());
                    for (Risen r : wave.named()) {
                        assertEquals(wave.room(), r.room(), "rises in its own room: " + r);
                        assertTrue(seen.add(r), "rises once: " + r);
                    }
                }
                assertEquals(risen.size(), seen.size(), "every restless dead rises: " + d.site());
                waves += ws.size();

                OptionalInt box = Rising.strongbox(d, risen);
                assertEquals(!risen.isEmpty(), box.isPresent(), "a strongbox only where a fight gives keys: " + d.site());
                if (box.isPresent()) {
                    boxes++;
                    Delve.Room room = d.room(box.getAsInt()).orElseThrow();
                    boolean hoard = !d.rooms(Delve.Room.Kind.HOARD).isEmpty();
                    assertTrue(hoard ? room.kind() == Delve.Room.Kind.HOARD
                            : ws.stream().anyMatch(x -> x.room() == room.id()), "hoard, else a risen room: " + d.site());
                    int g = Rising.strongboxGrade(d);
                    assertTrue(g >= d.band().low() && g <= d.band().high(), "graded within the band: " + d.site());
                }
            }
        }
        assertTrue(waves > 0, "some delves rise");
        assertTrue(boxes > 0, "some delves keep a strongbox");
    }

    @Test
    void aBiggerPartyBringsNamelessDeadNeverDoublesANamedOne() {
        assertEquals(0, Rising.nameless(3, 1), "a lone player meets only the named");
        assertEquals(0, Rising.nameless(0, 4), "no named, no nameless");
        assertEquals(2, Rising.nameless(3, 2));
        assertEquals(6, Rising.nameless(3, 4));
        assertEquals(1, Rising.nameless(1, 2), "at least one a player");
        for (int named = 1; named <= 9; named++) {
            for (int players = 1; players < 8; players++) {
                assertTrue(Rising.nameless(named, players + 1) > Rising.nameless(named, players), "grows with the party");
            }
        }
    }

    @Test
    void theBodyFollowsTheDeathAndTheYears() {
        assertEquals(Rising.Body.DROWNED, Rising.body(Death.FLOOD, Delve.Decay.FRESH));
        assertEquals(Rising.Body.DROWNED, Rising.body(Death.FLOOD, Delve.Decay.ANCIENT));
        assertEquals(Rising.Body.MOULDERED, Rising.body(Death.PLAGUE, Delve.Decay.OLD));
        assertEquals(Rising.Body.FLESH, Rising.body(Death.PLAGUE, Delve.Decay.WORN));
        assertEquals(Rising.Body.FLESH, Rising.body(Death.WAR, Delve.Decay.FRESH));
        assertEquals(Rising.Body.BONES, Rising.body(Death.WAR, Delve.Decay.ANCIENT));
    }
}
