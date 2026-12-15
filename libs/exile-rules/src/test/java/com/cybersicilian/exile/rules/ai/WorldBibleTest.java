package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Saga;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #3464: the world bible is the writer's cached prefix, so it must be the same bytes every time a world renders it, and
 * long enough that the house rules and the bible together pass the API's smallest cacheable prefix (512 tokens on
 * Claude Opus 5.5; about 2,000 characters of English).
 */
class WorldBibleTest {
    private static final Path NAMING = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};
    /** Fifty years: enough for realms, houses and a saga; the bible's shape does not need the full three centuries. */
    private static final int SEASONS_RUN = 200;

    private static String bible(long seed) {
        assertTrue(Files.isDirectory(NAMING), "the Peoples data: " + NAMING.toAbsolutePath());
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), SEASONS_RUN, (r, x) -> all.addAll(r.events()));
        StoryWorld w = new StoryWorld(end.state(), end.world(), f.config(), all);
        LedgerNames n = new LedgerNames(w, Peoples.load(NAMING), seed, -300, WorldBibleTest::season);
        String text = WorldBible.of(w, n, Saga.of(w, Director.Config.inPlay()), Map.of());
        for (Holding top : w.ix.tops()) {
            String realm = n.name(new Ref.HoldingRef(top.id()));
            assertTrue(text.contains(realm) || text.contains("more."), "seed " + seed + " lists its realm " + realm);
        }
        return text;
    }

    private static String season(int turn) {
        return SEASONS[Math.floorMod(turn, 4)] + " of year " + Math.floorDiv(turn, 4);
    }

    @Test
    void theSameWorldRendersTheSameBible() {
        String first = bible(7);
        assertEquals(first, bible(7), "the same history, byte for byte the same bible");
        assertNotEquals(first, bible(2), "another world, another bible");
        System.out.println(first);
    }

    @Test
    void rulesAndBibleTogetherAreLongEnoughToCache() {
        String text = bible(7);
        assertTrue(text.startsWith(WorldBible.HEAD), "it opens by saying it is background");
        assertTrue(text.contains(WorldBible.VOICE), "it carries the house voice");
        assertTrue(WriterPrompt.RULES.length() + text.length() > 2_400,
                "rules and bible: " + (WriterPrompt.RULES.length() + text.length()) + " characters");
        assertTrue(text.length() <= WorldBible.LONGEST, "capped: " + text.length());
    }

    @Test
    void aCutBibleEndsOnAWholeLine() {
        String line = "- a line of the ledger, the same each time\n";
        String cut = WorldBible.cap(line.repeat(WorldBible.LONGEST / line.length() + 10));
        assertTrue(cut.length() <= WorldBible.LONGEST);
        assertTrue(cut.endsWith("\n") && cut.length() % line.length() == 0, "cut at a line's end");
        assertEquals(cut, WorldBible.cap(cut), "a cut bible is cut no further");
        assertEquals("x\n", WorldBible.cap("x\n"), "a short bible is left whole");
    }
}
