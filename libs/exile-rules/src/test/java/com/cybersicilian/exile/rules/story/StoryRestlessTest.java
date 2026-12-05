package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.story.delve.Restless.Risen;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A delve with no beast is held by its own dead (#2346, Ian's card 2026-12-05): over featured histories, the dead who
 * rise are the delve's own graves, never in a place a living beast holds, fiercer for violent deaths in old places,
 * and a living house's crypt keeps its dead by age quiet.
 */
class StoryRestlessTest {
    private static final long[] SEEDS = {1, 2, 3};

    @Test
    void theDeadOfABeastlessDelveRiseFromTheirOwnGraves() {
        Director.Config cfg = Director.Config.defaults();
        Map<String, Integer> risenBy = new TreeMap<>();
        Map<String, Integer> wraths = new TreeMap<>();
        int risen = 0, quietCrypts = 0, held = 0;
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Delve d : Delves.plan(w, cfg)) {
                List<Risen> rs = Restless.of(d, w);
                assertEquals(rs, Restless.of(d, w), "one delve, one list: " + d.site());
                boolean beast = d.contents().stream().anyMatch(c -> c instanceof Content.Lair l && l.alive());
                assertEquals(beast, Restless.beastHeld(d));
                if (beast) {
                    held++;
                    assertEquals(List.of(), rs, "a living beast holds " + d.site());
                    continue;
                }
                boolean kept = Restless.keptCrypt(d, w);
                for (Risen r : rs) {
                    Delve.Room room = d.room(r.room()).orElseThrow();
                    assertTrue(room.contents().contains(r.grave()), "a grave in its room: " + r);
                    assertTrue(w.event(r.event()).isPresent(), "cites a told death: " + r);
                    assertTrue(w.resolves(r.dead()), "a ledger person: " + r);
                    assertTrue(!kept || r.death() != Death.AGE, "a kept crypt's dead by age lie still: " + r);
                    if (r.wrath() == Restless.Wrath.VENGEFUL) assertEquals(2, Restless.violence(r.death()));
                    if (r.death() == Death.AGE) assertNotEquals(Restless.Wrath.VENGEFUL, r.wrath());
                    wraths.merge(r.wrath().name(), 1, Integer::sum);
                }
                long graves = d.contents().stream().filter(c -> c instanceof Content.Grave).count();
                if (!rs.isEmpty()) risenBy.merge(d.shell().name(), 1, Integer::sum);
                if (d.shell() == Delve.Shell.CRYPT && graves > 0 && rs.isEmpty()) quietCrypts++;
                risen += rs.size();
            }
        }
        System.out.println("Restless dead over seeds 1-3: " + risen + " risen; delves with risen by shell " + risenBy
                + "; wrath " + wraths + "; quiet crypts " + quietCrypts + "; beast-held " + held);
        assertTrue(risenBy.containsKey("CRYPT"), "a crypt's dead rise: " + risenBy);
        assertTrue(risenBy.containsKey("BARROW"), "a barrow's dead rise: " + risenBy);
        assertTrue(risenBy.containsKey("VILLAGE") || risenBy.containsKey("KEEP"), "a ruin's dead rise: " + risenBy);
        assertTrue(quietCrypts > 0, "a living house keeps its crypt quiet");
    }
}
