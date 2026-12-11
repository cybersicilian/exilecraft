package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.story.facts.Wording;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1634: the landmarks' and the wayside's books say only what happened. Each book, on a ledger site and on none, over
 * many draws: every name in it is the site's account's, the landmark's own (its name, from the geography) or the authored
 * Starfall spine's, and every number is the account's or the map's (the paces to the Foundry, a summit's height). A book
 * on a site tells its account: who raised it, when, who kept it last and the Chronicle's lines there.
 */
class LandmarkPagesTest {
    /** The authored spine and the books' own title words: no figure, place or date of the history among them. */
    private static final Set<String> SPINE = Set.of("Starwatch", "Wandering", "Light", "Light's", "Artificer", "Artificers",
            "Foundry", "Foundry's", "Starfall", "Order", "Order's", "Sealed", "Gate", "Wither", "Hollow", "Star", "Unlit",
            "Watch", "Hollowed", "Log", "Notes", "Report", "Record", "Creed", "Rite", "Journal", "Note", "Book", "Trapper's",
            "Survey", "Tuner's", "Trig", "Height", "Day");
    private static final String NAME = "Ashmere Observatory";
    private static final String HEIGHT = "1,204";

    private static final SiteAccount ACCOUNT = new SiteAccount(7, Site.Kind.ORDER_HOUSE, "starwatch", "Ashmere",
            Optional.of("House Vell"), Optional.of("Mara of House Vell"), Optional.of("Tobin II of House Vell"),
            List.of("Tobin II of House Vell", "Edda of House Vell"), Optional.of("the spring, 212 years before the Fall"),
            Optional.of(new SiteAccount.Fall("the autumn, 40 years before the Fall", Site.How.RAZED)),
            List.of("On the 9th of Haying, year 3 of the Fall, Edda of House Vell died of the plague at Ashmere",
                    "In the winter, 41 years before the Fall, House Corr sacked Ashmere"));

    private static final List<BiFunction<LandmarkPages.Story, SplittableRandom, LandmarkPages.Book>> BOOKS = List.of(
            LandmarkPages::observatoryLog, LandmarkPages::hedgeNotes, LandmarkPages::gateReport, LandmarkPages::sealedRecord,
            LandmarkPages::hollowedCreed, LandmarkPages::reliquaryRite, LandmarkPages::trapperJournal,
            LandmarkPages::bellKeeperLog, LandmarkPages::surveyNote, LandmarkPages::tunerLog, LandmarkPages::workshopLog,
            (s, r) -> LandmarkPages.trigLog(s, HEIGHT));

    private static LandmarkPages.Story story(Optional<SiteAccount> a) {
        return new LandmarkPages.Story(NAME, "north-west", 2300, a);
    }

    private static List<String> problems(LandmarkPages.Book b, List<String> facts) {
        List<String> out = new ArrayList<>();
        for (String text : prepend(b.title(), b.pages())) out.addAll(Wording.unbacked(text, facts, SPINE));
        if (!facts.contains(b.author())) out.addAll(Wording.unbacked(b.author(), facts, SPINE));
        return out;
    }

    private static List<String> prepend(String first, List<String> rest) {
        List<String> l = new ArrayList<>(List.of(first));
        l.addAll(rest);
        return l;
    }

    @Test
    void everyBookSaysOnlyWhatTheLedgerAndTheMapHold() {
        List<String> geography = List.of(NAME, "2300", HEIGHT);
        List<String> bound = new ArrayList<>(geography);
        bound.addAll(ACCOUNT.facts());
        for (int i = 0; i < BOOKS.size(); i++) {
            for (long seed = 0; seed < 40; seed++) {
                LandmarkPages.Book none = BOOKS.get(i).apply(story(Optional.empty()), new SplittableRandom(seed));
                assertEquals(List.of(), problems(none, geography), "book " + i + " on no site: " + none.pages());
                LandmarkPages.Book on = BOOKS.get(i).apply(story(Optional.of(ACCOUNT)), new SplittableRandom(seed));
                assertEquals(List.of(), problems(on, bound), "book " + i + " on a site: " + on.pages());
            }
        }
    }

    @Test
    void aBookOnASiteTellsItsAccount() {
        for (int i = 0; i < BOOKS.size() - 1; i++) {   // the trig log is a page of bearings, not a history
            String text = String.join("\n", BOOKS.get(i).apply(story(Optional.of(ACCOUNT)), new SplittableRandom(1)).pages());
            assertTrue(text.contains("House Vell"), "book " + i + " names who raised it: " + text);
            assertTrue(text.contains("the spring, 212 years before the Fall"), "book " + i + " dates it: " + text);
            assertTrue(text.contains("Razed in the autumn, 40 years before the Fall"), "book " + i + " tells its fall: " + text);
            assertTrue(text.contains(ACCOUNT.lines().get(1)), "book " + i + " tells the Chronicle's lines: " + text);
        }
        String rite = String.join("\n", LandmarkPages.reliquaryRite(story(Optional.of(ACCOUNT)), new SplittableRandom(1)).pages());
        assertTrue(rite.contains("Here lie Tobin II of House Vell, Edda of House Vell"), rite);
        assertTrue(rite.contains("Sealed for the Order"), rite);
        assertFalse(rite.contains("Sealed by Tobin II of House Vell"), rite);
    }

    @Test
    void aBookOnNoSiteNamesNoOne() {
        for (int i = 0; i < BOOKS.size(); i++) {
            LandmarkPages.Book b = BOOKS.get(i).apply(story(Optional.empty()), new SplittableRandom(3));
            String text = String.join("\n", b.pages());
            assertFalse(text.contains("House"), "book " + i + ": " + text);
            assertTrue(b.author().startsWith("the "), "book " + i + " is signed by its role: " + b.author());
        }
    }
}
