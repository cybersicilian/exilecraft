package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.artifact.ArtifactCard;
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
import com.cybersicilian.exile.rules.story.facts.SiteTexts;
import com.cybersicilian.exile.rules.story.facts.Wording;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #3278: ledger-backed text across memorial stones (battlefields and tombs), artifact histories (every deed of an
 * heirloom's life from {@code ArtifactMade}/{@code ArtifactMoved}), and placed lore books' site-account pages. Every
 * rendered text over seeded 300-year histories passes {@link Wording#unbacked} with zero unbacked names or numbers.
 */
class LedgerTextTest {
    private static final long[] SEEDS = {1, 2, 3};
    private static final Path NAMING = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};
    private static final Set<String> WAKE_LEXICON = Set.of("Wake");

    private record Run(StoryWorld world, Annals annals, List<SiteAccount> accounts) {
    }

    private static Run run(long seed) {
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
        LedgerNames n = new LedgerNames(w, peoples, seed, -300, LedgerTextTest::season);
        return new Run(w, annals, SiteAccounts.of(w, n, lines));
    }

    private static String season(int turn) {
        return "the " + SEASONS[Math.floorMod(turn, 4)] + " of year " + turn / StoryWorld.TURNS_A_YEAR;
    }

    @Test
    void memorialStonesAtBattlefieldsAndTombsAreBackedByTheLedger() {
        int battlefields = 0, tombs = 0;
        for (long seed : SEEDS) {
            Run r = run(seed);
            for (SiteAccount a : r.accounts()) {
                Optional<String> stone = SiteTexts.memorialStone(a);
                if (a.kind() != Site.Kind.BATTLEFIELD && a.kind() != Site.Kind.TOMB) {
                    assertTrue(stone.isEmpty(), "non-battlefield/tomb site gets no memorial stone: " + a.kind());
                    continue;
                }
                if (stone.isEmpty()) continue;
                assertEquals(List.of(), Wording.unbacked(stone.get(), a.facts(), Set.of()),
                        "unbacked stone at site " + a.site() + " (" + a.kind() + "): " + stone.get());
                if (a.kind() == Site.Kind.BATTLEFIELD) battlefields++;
                else tombs++;
            }
        }
        assertTrue(battlefields > 0, "seeded histories produce battlefield memorial stones");
        assertTrue(tombs > 0, "seeded histories produce tomb memorial stones");
    }

    @Test
    void artifactHistoriesTellEveryDeedAndPassWordingUnbacked() {
        int totalCards = 0, withDeeds = 0;
        for (long seed : SEEDS) {
            Run r = run(seed);
            Map<Integer, ArtifactCard> cards = r.annals().cards();
            Map<Integer, List<String>> facts = r.annals().cardFacts();
            assertFalse(cards.isEmpty(), "seeded history commissions heirlooms");
            for (Map.Entry<Integer, ArtifactCard> e : cards.entrySet()) {
                totalCards++;
                ArtifactCard card = e.getValue();
                assertFalse(card.history().isEmpty(), "artifact " + e.getKey() + " has a making sentence");
                if (card.history().size() > 1) withDeeds++;
                List<String> f = facts.getOrDefault(e.getKey(), List.of());
                for (String line : card.history()) {
                    assertEquals(List.of(), Wording.unbacked(line, f, WAKE_LEXICON),
                            "unbacked heirloom history for artifact " + e.getKey() + ": " + line + " (facts=" + f + ")");
                }
            }
        }
        assertTrue(totalCards > 0, "at least one heirloom generated");
        assertTrue(withDeeds > 0, "at least one heirloom records post-making ledger deeds");
    }

    @Test
    void placedLoreBookAccountPagesPassWordingUnbacked() {
        int rendered = 0;
        for (long seed : SEEDS) {
            Run r = run(seed);
            for (SiteAccount a : r.accounts()) {
                List<String> pages = SiteTexts.bookAccountPages(a);
                assertFalse(pages.isEmpty(), "site " + a.site() + " yields at least one account page");
                for (String page : pages) {
                    assertEquals(List.of(), Wording.unbacked(page, a.facts(), Set.of()),
                            "unbacked placed-book account at site " + a.site() + ": " + page);
                }
                rendered++;
            }
        }
        assertTrue(rendered > 0, "placed lore book account pages rendered for ledger sites");
    }
}
