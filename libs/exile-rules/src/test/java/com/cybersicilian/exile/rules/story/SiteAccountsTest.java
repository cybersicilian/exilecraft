package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.FeaturedFixture;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.story.facts.SiteAccounts;
import com.cybersicilian.exile.rules.story.facts.Wording;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1634: a site's account says only what happened. Over seeded 300-year histories, every name in every account (the
 * site, its house, the elder, the keeper, the dead) is the ledger's name for a figure or place that resolves, every season
 * is the calendar's for a turn of the history, every line is the Chronicle's line of an event at that site, and the same
 * seed gives the same accounts. {@link Wording#unbacked} turns down a name or a number from nowhere.
 */
class SiteAccountsTest {
    private static final long[] SEEDS = {1, 2, 3};
    private static final Path NAMING = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};

    /** A history and the Chronicle's lines at each site, as {@code Prehistory.Teller} tells them. */
    private record Told(StoryWorld w, LedgerNames n, Map<Integer, List<String>> lines, List<SiteAccount> accounts) {
    }

    private static Told told(long seed) {
        assertTrue(Files.isDirectory(NAMING), "the Peoples data: " + NAMING.toAbsolutePath());
        Peoples peoples = Peoples.load(NAMING);
        RealmFixture.Setup f = FeaturedFixture.setup(seed, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> all.addAll(r.events()));
        StoryWorld w = new StoryWorld(end.state(), end.world(), f.config(), all);
        Annals annals = new Annals(f.genesis(), f.lands(), f.config(), -300);
        Map<Integer, List<String>> lines = new HashMap<>();
        for (RealmEvent e : all) {
            annals.tell(e, 30).ifPresent(t -> e.head().site().ifPresent(s ->
                    lines.computeIfAbsent(s.v(), k -> new ArrayList<>()).add(annals.date(e.turn()) + ", " + t)));
        }
        LedgerNames n = new LedgerNames(w, peoples, seed, -300, SiteAccountsTest::season);
        return new Told(w, n, lines, SiteAccounts.of(w, n, lines));
    }

    private static String season(int turn) {
        return "the " + SEASONS[Math.floorMod(turn, 4)] + " of year " + turn / StoryWorld.TURNS_A_YEAR;
    }

    /** Every name the ledger can give a person, house or site of this history. */
    private static Set<String> ledgerNames(Told t) {
        Set<String> out = new HashSet<>();
        Stream.concat(t.w().s.people().stream().map(p -> Ref.of(p.id())), t.w().s.lineages().stream().map(l -> Ref.of(l.id())))
                .filter(t.w()::resolves).forEach(r -> out.add(t.n().name(r)));
        t.w().s.houses().forEach(h -> out.add(t.n().name(Ref.of(h.id()))));
        t.w().s.sites().forEach(s -> out.add(t.n().name(Ref.of(s.id()))));
        return out;
    }

    @Test
    void everyFactInAnAccountResolvesToTheLedger() {
        int[] seen = new int[7];
        for (long seed : SEEDS) {
            Told t = told(seed);
            Set<String> names = ledgerNames(t);
            Set<String> seasons = new HashSet<>();
            for (int turn = 0; turn <= t.w().turn(); turn++) seasons.add(season(turn));
            assertEquals(t.w().s.sites().size(), t.accounts().size(), "an account for every site");
            for (SiteAccount a : t.accounts()) {
                Site s = t.w().s.sites().stream().filter(x -> x.id().v() == a.site()).findFirst().orElseThrow();
                String at = "site " + a.site() + " (" + a.kind() + "): ";
                assertEquals(s.kind(), a.kind());
                assertEquals(s.builder().v(), a.people());
                assertTrue(names.contains(a.name()), at + "its name " + a.name());
                a.house().ifPresent(h -> assertTrue(names.contains(h), at + "its house " + h));
                a.elder().ifPresent(p -> assertTrue(names.contains(p), at + "its elder " + p));
                assertTrue(a.keeper().isEmpty(), at + "births and deaths do not establish a keeper");
                a.dead().forEach(p -> assertTrue(names.contains(p), at + "its dead " + p));
                a.built().ifPresent(x -> assertTrue(seasons.contains(x), at + "built " + x));
                a.fell().ifPresent(x -> assertTrue(seasons.contains(x.when()), at + "fell " + x.when()));
                assertTrue(a.fell().isEmpty() || !s.standing(), at + "a standing site has no fall");
                List<String> told = t.lines().getOrDefault(a.site(), List.of());
                assertTrue(told.containsAll(a.lines()) && a.lines().size() <= SiteAccounts.LINES, at + "its lines are its own");
                seen[0] += a.house().isPresent() ? 1 : 0;
                seen[1] += a.elder().isPresent() ? 1 : 0;
                seen[2] += a.keeper().isPresent() ? 1 : 0;
                seen[3] += a.dead().isEmpty() ? 0 : 1;
                seen[4] += a.built().isPresent() ? 1 : 0;
                seen[5] += a.fell().isPresent() ? 1 : 0;
                seen[6] += a.lines().isEmpty() ? 0 : 1;
            }
        }
        System.out.printf("accounts with: house %d, elder %d, keeper %d, dead %d, built %d, fell %d, lines %d%n",
                seen[0], seen[1], seen[2], seen[3], seen[4], seen[5], seen[6]);
        for (int i = 0; i < seen.length; i++) if (i != 2) assertTrue(seen[i] > 0, "some account has field " + i);
    }

    @Test
    void theSameSeedGivesTheSameAccounts() {
        assertEquals(told(2).accounts(), told(2).accounts());
    }

    @Test
    void aNameOrNumberFromNowhereIsTurnedDown() {
        List<String> facts = List.of("Mara of House Vell", "the spring, 212 years before the Fall");
        Set<String> spine = Set.of("Starwatch");
        assertEquals(List.of(), Wording.unbacked("Raised by Mara of House Vell for the Starwatch in the spring, 212 years "
                + "before the Fall.", facts, spine));
        assertEquals(List.of("a name from nowhere: Tobin", "a number from nowhere: 41"),
                Wording.unbacked("Kept by Mara and then by Tobin for 41 winters.", facts, spine));
    }

    @Test
    void aBackedNamesPossessiveIsBackedAndAStrangersIsNot() {
        List<String> facts = List.of("Mara", "House Vell", "Widow's Ford");
        assertEquals(List.of(), Wording.unbacked("It came off Mara's bench by Widow's Ford, in the Vells' hall.", facts,
                Set.of("Vells")));
        assertEquals(List.of("a name from nowhere: Tobin's", "a name from nowhere: Widow"),
                Wording.unbacked("It came off Tobin's bench, and the Widow wept.", facts, Set.of()));
    }
}
