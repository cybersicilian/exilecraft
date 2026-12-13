package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.skald.gen.ExileRecovery;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1722 (Skald P6): the Recovery archetype written in Skald ({@code tools/skald/packages/recovery.skald}, compiled
 * to {@link ExileRecovery}) builds the questline {@link Arcs}' Java builds, for every Recovery lead of the story
 * tests' seeds, in every shape and tenor the lead allows.
 */
class SkaldRecoveryTest {
    private static final long[] SEEDS = {7, 11, 2027, 3, 42};
    private static final int LANDS = 40;
    private static final Director.Config CFG = Director.Config.defaults();

    private static StoryWorld world(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> all.addAll(r.events()));
        return new StoryWorld(end.state(), end.world(), f.config(), all);
    }

    @Test
    void skaldsRecoveryIsArcsRecovery() {
        int built = 0;
        Set<Hook.Kind> hooks = EnumSet.noneOf(Hook.Kind.class);
        for (long seed : SEEDS) {
            StoryWorld w = world(seed);
            for (Lead l : Hooks.find(w, CFG)) {
                if (l.archetype() != Archetype.RECOVERY) continue;
                assertTrue(SkaldArcs.questFor(ExileRecovery.IR, l).isPresent(), "a quest on " + l.hook().kind());
                hooks.add(l.hook().kind());
                for (ArcShape shape : l.shapes()) {
                    for (Tenor tenor : Tellings.tenors(l, shape, w)) {
                        Questline java = Arcs.build(l, shape, tenor, w, CFG);
                        Questline skald = SkaldArcs.build(ExileRecovery.IR, l, shape, tenor, w, CFG);
                        assertEquals(java, skald, "seed " + seed + " " + l.subject() + " as " + shape + " in " + tenor);
                        assertEquals(List.of(), Checks.check(skald, w), skald.id() + " in " + tenor);
                        built++;
                    }
                }
            }
        }
        assertTrue(built > 0, "the seeds raise Recovery leads");
        assertTrue(hooks.contains(Hook.Kind.HEIRLOOM_LOST) || hooks.contains(Hook.Kind.HEIRLOOM_TAKEN), "a hook of each kind: " + hooks);
    }

    /** The script's tenors are the ones the Java lets a Recovery lead play, with and without a rival. */
    @Test
    void theScriptDeclaresTheTenorsTheJavaPlays() {
        for (var quest : ExileRecovery.IR.quests()) {
            boolean rival = quest.cast().stream().anyMatch(r -> r.name().equals("rival"));
            Set<Tenor> java = rival ? EnumSet.of(Tenor.REVENGE, Tenor.GREED, Tenor.BELONGING, Tenor.MERCY, Tenor.DUTY)
                    : EnumSet.of(Tenor.BELONGING, Tenor.GREED, Tenor.DEBT, Tenor.DUTY, Tenor.GRIEF, Tenor.FAITH);
            Set<Tenor> skald = EnumSet.noneOf(Tenor.class);
            for (String t : quest.tenors()) skald.add(Tenor.valueOf(t.toUpperCase()));
            assertEquals(java, skald, quest.name());
        }
    }
}
