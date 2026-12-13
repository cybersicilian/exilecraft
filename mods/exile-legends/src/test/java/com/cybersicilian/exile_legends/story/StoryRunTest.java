package com.cybersicilian.exile_legends.story;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.ArcShape;
import com.cybersicilian.exile.rules.story.Archetype;
import com.cybersicilian.exile.rules.story.Beat;
import com.cybersicilian.exile.rules.story.Cast;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Ending;
import com.cybersicilian.exile.rules.story.Hook;
import com.cybersicilian.exile.rules.story.Mood;
import com.cybersicilian.exile.rules.story.Objective;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.Telling;
import com.cybersicilian.exile.rules.story.Tenor;
import com.cybersicilian.exile.rules.story.Undertaking;
import com.cybersicilian.exile.rules.story.Verb;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A questline walked start to finish (#1660): stages, a step's own choice, the endings, a recast, and the save's tree. */
class StoryRunTest {
    private static final UUID ANN = new UUID(1, 1), BEN = new UUID(1, 2);
    private static final Ref.PersonRef PATRON = Ref.of(new PersonId(7)), FOE = Ref.of(new PersonId(9));
    private static final Ref.LandRef HOME = Ref.of(new LandId(3));

    private static Objective go(Verb v, Ref to) {
        return Objective.of(v, to, Optional.of(HOME));
    }

    private static Ending ending(String key, Objective... steps) {
        return Ending.of(key, List.of(steps), List.of(Deed.of(Deed.Kind.GRUDGE_SETTLED, PATRON)),
                List.of(Reward.gain(Ref.of(new HouseId(2)))));
    }

    private static Questline questline(boolean withFoe) {
        Undertaking setup = new Undertaking(Beat.SETUP, "story.vengeance.setup", List.of(
                new Undertaking.Stage(List.of(go(Verb.REACH, HOME), go(Verb.TALK, PATRON))),
                new Undertaking.Stage(List.of(go(Verb.FIND, FOE)))), List.of());
        Undertaking turn = Undertaking.of(Beat.REVERSAL, "story.shape.vengeance.reversal", List.of(), List.of())
                .choosing(List.of(ending("story.vengeance.end.spare", go(Verb.TALK, FOE)),
                        ending("story.vengeance.end.warn", go(Verb.TALK, PATRON))));
        List<Ending> ends = withFoe
                ? List.of(ending("story.vengeance.end.kill", go(Verb.REACH, HOME), go(Verb.SLAY, FOE)),
                        ending("story.vengeance.end.forgive", go(Verb.TALK, PATRON)))
                : List.of(ending("story.vengeance.end.forgive", go(Verb.TALK, PATRON)),
                        ending("story.vengeance.end.leave", go(Verb.REACH, HOME)));
        return new Questline("vengeance:7:9", Archetype.VENGEANCE, Optional.empty(), ArcShape.VENGEANCE,
                new Hook(Hook.Kind.KIN_SLAIN, 41L, 12), new ActBand(1, 2),
                List.of(new Cast(Role.PATRON, PATRON), new Cast(Role.TARGET, FOE)), List.of(setup, turn), ends,
                Telling.of(Tenor.REVENGE, Mood.GRIM), "story.vengeance.vengeance");
    }

    @Test
    void aStageWaitsForAllItsObjectives() {
        Questline q = questline(true);
        StoryRun run = StoryRun.begun(q.id(), ANN, 5);
        assertEquals(2, run.open(q).size());
        StoryRun.Moved one = run.met(q, 1);
        assertTrue(one.landed().isEmpty());
        assertEquals(List.of(0), one.run().open(q).stream().map(StoryRun.Open::at).toList());
        assertEquals(one.run(), one.run().met(q, 1).run(), "an objective met twice moves nothing");
        StoryRun.Moved two = one.run().met(q, 0);
        assertEquals(1, two.run().stage());
        assertEquals(Verb.FIND, two.run().open(q).get(0).objective().verb());
    }

    @Test
    void aStepsOwnChoiceThenTheEndings() {
        Questline q = questline(true);
        StoryRun run = StoryRun.begun(q.id(), ANN, 5).with(BEN);
        run = run.met(q, 0).run().met(q, 1).run();
        StoryRun.Moved found = run.met(q, 0);
        assertEquals(1, found.landed().size(), "the first step is done");
        run = found.run();
        assertEquals(1, run.step());
        assertEquals(2, run.choice(q).size(), "the turn has no stages: its own choice is open at once");
        assertTrue(run.open(q).isEmpty(), "nothing to do until a road is picked");
        assertEquals(run, run.pick(q, "story.vengeance.end.kill"), "a road of another choice cannot be picked");
        run = run.pick(q, "story.vengeance.end.spare");
        StoryRun.Moved spared = run.met(q, 0);
        assertFalse(spared.over());
        assertTrue(spared.landed().get(0) instanceof StoryRun.Landed.Ended e && !e.last());
        run = spared.run();
        assertEquals(q.undertakings().size(), run.step());
        assertEquals(q.endings(), run.choice(q));
        run = run.pick(q, "story.vengeance.end.kill");
        assertEquals(Verb.REACH, run.open(q).get(0).objective().verb());
        run = run.met(q, 0).run();
        assertEquals(Verb.SLAY, run.open(q).get(0).objective().verb());
        StoryRun.Moved done = run.met(q, 1);
        assertTrue(done.over());
        assertEquals(Set.of(ANN, BEN), done.run().members());
    }

    @Test
    void aRecastDropsARoadThatIsGone() {
        Questline was = questline(true), now = questline(false);
        StoryRun run = StoryRun.begun(was.id(), ANN, 5);
        run = run.met(was, 0).run().met(was, 1).run().met(was, 0).run();
        run = run.pick(was, "story.vengeance.end.spare").met(was, 0).run().put();
        StoryRun killing = run.pick(was, "story.vengeance.end.kill").met(was, 0).run();
        StoryRun fit = killing.fit(was, now);
        assertTrue(fit.road().isEmpty(), "the road is gone with the one it led to");
        assertFalse(fit.asked(), "the roads left are put again");
        assertEquals(now.endings(), fit.choice(now));
        StoryRun kept = run.pick(was, "story.vengeance.end.forgive").fit(was, now);
        assertEquals(Optional.of("story.vengeance.end.forgive"), kept.road());
    }

    @Test
    void theLedgerReadsBackWhatItWrote() {
        Questline q = questline(true);
        StoryRun run = StoryRun.begun(q.id(), ANN, 5).with(BEN).gave("token:PROOF").met(q, 1).run();
        Object tree = Json.parse(Json.write(Tree.encode(run)));
        assertEquals(run, Tree.decode(tree, StoryRun.class));
        Object told = Json.parse(Json.write(Tree.encode(q)));
        assertEquals(q, Tree.decode(told, Questline.class));
    }
}
