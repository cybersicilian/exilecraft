package com.cybersicilian.exile.rules.urun;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Java Urun translator against {@code tools/urun}'s own vectors (#3462): {@code urun_vectors.json} is written by
 * {@code tools/urun/vectors.py} from the Python translator (its fixtures, the Grove's inscriptions, every Urun lore
 * book, the lines Legends writes from a world's ledger, figures and coined words), and this port must write the same
 * Urun, glosses and page form for each, in order.
 */
class UrunTest {
    /** The tongue file the game ships, from the repository root or from libs/exile-rules. */
    private static final List<Path> TONGUE = List.of(
            Path.of("mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json"),
            Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json"));
    private static final List<Path> FIXTURES = List.of(Path.of("tools/urun/tests/fixtures.json"),
            Path.of("../../tools/urun/tests/fixtures.json"));

    static Urun tongue() {
        return Urun.parse(read(TONGUE));
    }

    private static String read(List<Path> candidates) {
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                try {
                    return Files.readString(p, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("not found from " + Path.of("").toAbsolutePath() + ": " + candidates);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> vectors() throws IOException {
        try (InputStream in = UrunTest.class.getResourceAsStream("/urun_vectors.json")) {
            assertNotNull(in, "urun_vectors.json is on the test classpath (tools/urun/vectors.py writes it)");
            return (Map<String, Object>) Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyVectorOfThePythonTranslatorIsWrittenTheSame() throws IOException {
        UrunTranslator t = new UrunTranslator(tongue());
        List<Object> cases = (List<Object>) vectors().get("cases");
        assertTrue(cases.size() >= 90, "the whole corpus: " + cases.size());
        List<String> wrong = new ArrayList<>();
        for (Object o : cases) {
            Map<String, Object> c = (Map<String, Object>) o;
            String en = (String) c.get("en");
            List<String> proper = new ArrayList<>();
            if (c.get("proper") != null) for (Object p : (List<Object>) c.get("proper")) proper.add((String) p);
            List<UrunTranslator.Tok> toks = t.translate(en, proper);
            StringBuilder gloss = new StringBuilder();
            for (UrunTranslator.Tok k : toks) {
                String g = k.gloss().isEmpty() ? k.urun() : k.gloss();
                boolean closes = g.length() == 1 && ".,;:!?)”'".indexOf(g.charAt(0)) >= 0;
                if (gloss.length() > 0 && !g.isEmpty() && !closes) gloss.append(' ');
                gloss.append(g);
            }
            if (!c.get("urun").equals(UrunTranslator.render(toks))) {
                wrong.add(en + "\n    want " + c.get("urun") + "\n    got  " + UrunTranslator.render(toks));
            } else if (!c.get("inline").equals(UrunTranslator.inline(toks))) {
                wrong.add(en + "\n    want " + c.get("inline") + "\n    got  " + UrunTranslator.inline(toks));
            } else if (!c.get("gloss").equals(gloss.toString())) {
                wrong.add(en + "\n    want " + c.get("gloss") + "\n    got  " + gloss);
            }
        }
        assertTrue(wrong.isEmpty(), wrong.size() + " of " + cases.size() + " differ:\n" + String.join("\n", wrong));
    }

    @Test
    @SuppressWarnings("unchecked")
    void theFixturesOfTheToolHold() {
        UrunTranslator t = new UrunTranslator(tongue());
        List<Object> cases = (List<Object>) Json.parse(read(FIXTURES));
        assertFalse(cases.isEmpty());
        for (Object o : cases) {
            Map<String, Object> c = (Map<String, Object>) o;
            assertEquals(c.get("urun"), UrunTranslator.render(t.translate((String) c.get("en"))), (String) c.get("en"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void numbersCountInTwelves() throws IOException {
        Urun u = tongue();
        assertEquals("gurtai", u.number(14));
        assertEquals("kavgurlom", u.number(59));
        assertEquals("masgur", u.number(60));
        assertEquals("mogkavgurdus", u.number(200));
        assertEquals("kavgurlomta", u.ordinal(59));
        for (Object o : (List<Object>) vectors().get("numbers")) {
            List<Object> row = (List<Object>) o;
            int n = ((Number) row.get(0)).intValue();
            assertEquals(row.get(1), u.number(n), "number " + n);
            assertEquals(row.get(2), u.ordinal(n), "ordinal " + n);
        }
    }

    @Test
    void endingsJoinByRule() {
        Urun u = tongue();
        assertEquals("rukut", u.affix("ruk", "t"));
        assertEquals("kurlayim", u.affix("kurla", "im"));
        assertEquals("rukimut", u.suffixes("ruk", "im", "t"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void aCoinedWordIsThePythonsAndNew() throws IOException {
        Urun u = tongue();
        java.util.Set<String> before = tongue().allWords();
        for (Object o : (List<Object>) vectors().get("coined")) {
            List<Object> row = (List<Object>) o;
            String word = u.coin((String) row.get(0));
            assertEquals(row.get(1), word, "coined for " + row.get(0));
            assertFalse(before.contains(word), word + " is new");
            assertEquals(word, u.coin((String) row.get(0)), "the same again");
        }
    }

    @Test
    void aPageKeepsWhatEachWordStandsFor() {
        UrunTranslator t = new UrunTranslator(tongue());
        assertEquals("Einhar rukut|oak piraka|plant.", UrunTranslator.inline(t.translate("Einhar planted the oak.")));
        assertEquals("Einhar rukut piraka.", UrunTranslator.render(t.translate("Einhar planted the oak.")));
    }

    private static SiteAccount site(int id, String name, String fell, Site.How how, String... lines) {
        return new SiteAccount(id, Site.Kind.WATCHTOWER, "artificer", name, Optional.empty(), Optional.empty(),
                Optional.empty(), List.of(), Optional.empty(),
                fell == null ? Optional.empty() : Optional.of(new SiteAccount.Fall(fell, how)), List.of(lines));
    }

    /** #3462's done line: a world's Grove holds Urun written from that world's own ledger. */
    @Test
    void theGroveTallyIsWrittenFromTheLedgersOwnPlaces() {
        List<SiteAccount> ledger = List.of(
                site(15, "Ashmere", "the winter, 4 years before the Fall", Site.How.ABANDONED),
                site(12, "Bellmere Watch", "the autumn, 12 years before the Fall", Site.How.RAZED),
                site(20, "Thornwick", null, null, "In the spring, 3 years before the Fall, Thornwick was founded"),
                site(21, "Quiet Hollow", null, null),
                site(30, "the crypt of House Vell", "the year before the Fall", Site.How.RAVAGED));
        List<GroveTally.Line> tally = GroveTally.lines(ledger, tongue());
        List<String> english = tally.stream().map(GroveTally.Line::english).toList();
        assertEquals(List.of("Einhar wrote the names of the road.",
                "Bellmere Watch was burned 12 years before the Starfall.",
                "Ashmere was left 4 years before the Starfall.",
                "the crypt of House Vell was taken by a beast 1 year before the Starfall.",
                "Thornwick stands.",
                "Remember them."), english, "the fallen first by ledger id, then the standing; a place never told is left out");
        assertEquals("Bellmere Watch Silkat tor gur yenul kurash eka.", tally.get(1).urun());
        assertEquals("Bellmere_Watch Silkat|Starfall tor|before gur|12 yenul|year kurash|burn eka|was.",
                tally.get(1).page(), "a page keeps what each word stands for, and the place's name whole");
        assertEquals("Thornwick taru.", tally.get(4).urun());
        for (GroveTally.Line l : tally) assertFalse(l.page().contains("\n") || l.page().isBlank());
        assertEquals(GroveTally.TITLE.toLowerCase(java.util.Locale.ROOT) + ".", UrunTranslator.render(
                new UrunTranslator(tongue()).translate("The names of the road.")).toLowerCase(java.util.Locale.ROOT));

        List<SiteAccount> other = List.of(site(3, "Marlow", "the summer, 40 years before the Fall", Site.How.CLEARED));
        assertEquals("The beast of Marlow was killed 40 years before the Starfall.",
                GroveTally.lines(other, tongue()).get(1).english(), "another world, another tally");
        assertTrue(GroveTally.lines(List.of(), tongue()).isEmpty(), "an empty ledger has nothing to tell");
        assertTrue(GroveTally.lines(List.of(site(1, "Quiet Hollow", null, null)), tongue()).isEmpty());
    }
}
