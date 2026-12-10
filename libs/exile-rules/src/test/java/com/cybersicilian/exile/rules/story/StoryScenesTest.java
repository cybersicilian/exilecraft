package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.story.Scenes.Scene;
import com.cybersicilian.exile.rules.story.Scenes.SceneKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #1699: a season's events become road scenes, each citing a fact that is there, with a choice. */
class StoryScenesTest {
    private static final int YEARS = 60;
    private static final UUID ME = UUID.fromString("00000000-0000-0000-0000-000000001699");

    @Test
    void seasonsBecomeScenesThatCiteTheirFacts() {
        Set<SceneKind> seen = EnumSet.noneOf(SceneKind.class);
        for (long seed : new long[]{7, 11, 2027}) {
            RealmFixture.Setup f = RealmFixture.setup(seed, 40);
            List<RealmEvent> all = new ArrayList<>();
            History.run(f.genesis(), f.world(), f.config(), YEARS, (r, x) -> {
                all.addAll(r.events());
                if (r.next().turn() % 4 != 0) return;
                StoryWorld w = new StoryWorld(r.next(), x, f.config(), all);
                Circle c = new Circle(ME, w, List.of(), List.of(), Optional.empty(), Optional.empty(),
                        false, Renown.none(ME), List.of(), List.of(), List.of());
                List<Scene> scenes = Scenes.find(c, List.of(), 3);
                assertTrue(scenes.size() <= 3);
                assertEquals(scenes, Scenes.find(c, List.of(), 3), "deterministic");
                for (Scene s : scenes) {
                    seen.add(s.kind());
                    assertFalse(s.facts().isEmpty());
                    s.facts().forEach(fact -> assertTrue(c.holds(fact), "cites a fact that is there: " + fact));
                    assertTrue(s.choices().size() >= 2);
                    s.cast().forEach(k -> assertTrue(w.resolves(k.ref()), "cast resolves: " + k));
                }
            });
        }
        assertTrue(seen.size() >= 2, "two kinds of scene: " + seen);
    }
}
