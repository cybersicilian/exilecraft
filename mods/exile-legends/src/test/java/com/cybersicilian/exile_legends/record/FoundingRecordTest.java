package com.cybersicilian.exile_legends.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.story.facts.SiteAccounts;
import com.cybersicilian.exile.rules.story.facts.Wording;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * #3277: the Founding Record reads from the realm ledger's {@link SiteAccount}s rather than simulating its own cast
 * with {@code Random}. Over seeded histories and fixture accounts, every book's title, author and pages pass
 * {@link Wording#unbacked} against the accounts and the authored Starfall spine, and a fallen watchtower's log tells
 * the exact same fall as the Chronicle.
 */
class FoundingRecordTest {
    private static final Path NAMING = Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming");
    private static final Path REALM = Path.of("src/main/resources/data/exile_legends/legends/realm");
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};

    /** Authored Starfall spine and book title words: no figure, place or date of the history among them. */
    private static final Set<String> SPINE = Set.of(
            "Order", "Order's", "Foundry", "Foundry's", "Starfall", "Tolling", "Ring", "Night", "Wake", "Einhar",
            "Grove", "Archive", "Tower", "Log", "Letter", "Left", "Notes", "Record", "The");

    private static final SiteAccount FALLEN_TOWER = new SiteAccount(
            12, Site.Kind.WATCHTOWER, "artificer", "Bellmere Watch",
            Optional.of("House Vell"), Optional.of("Mara of House Vell"), Optional.empty(),
            List.of("Tobin II of House Vell"), Optional.of("the spring, 140 years before the Fall"),
            Optional.of(new SiteAccount.Fall("the autumn, 12 years before the Fall", Site.How.RAZED)),
            List.of("In the autumn, 12 years before the Fall, House Corr razed Bellmere Watch"));

    private static final SiteAccount SURVEY_POST = new SiteAccount(
            15, Site.Kind.ORDER_HOUSE, "starwatch", "Ashmere",
            Optional.of("House Sorn"), Optional.of("Edda of House Sorn"), Optional.empty(),
            List.of(), Optional.of("the summer, 90 years before the Fall"),
            Optional.of(new SiteAccount.Fall("the winter, 4 years before the Fall", Site.How.ABANDONED)),
            List.of("In the winter, 4 years before the Fall, Ashmere was abandoned"));

    private static final SiteAccount WORKSHOP = new SiteAccount(
            18, Site.Kind.MINE, "artificer", "Coppercut",
            Optional.of("House Vell"), Optional.of("Mara of House Vell"), Optional.empty(),
            List.of(), Optional.of("the spring, 80 years before the Fall"), Optional.empty(),
            List.of());

    private static final SiteAccount VILLAGE = new SiteAccount(
            21, Site.Kind.HAMLET, "settler", "Hartford",
            Optional.of("House Bram"), Optional.of("Oren of House Bram"), Optional.empty(),
            List.of("Bess of House Bram"), Optional.of("the autumn, 30 years before the Fall"), Optional.empty(),
            List.of("In the autumn, 30 years before the Fall, House Bram founded Hartford"));

    private static final List<SiteAccount> FIXTURE = List.of(FALLEN_TOWER, SURVEY_POST, WORKSHOP, VILLAGE);

    private static List<String> allFacts(List<SiteAccount> accounts) {
        List<String> out = new ArrayList<>();
        for (SiteAccount a : accounts) out.addAll(a.facts());
        return out;
    }

    private static List<String> problems(LoreBooks.Book b, List<String> facts) {
        List<String> out = new ArrayList<>();
        out.addAll(Wording.unbacked(b.title(), facts, SPINE));
        if (!facts.contains(b.author())) out.addAll(Wording.unbacked(b.author(), facts, SPINE));
        out.addAll(Wording.unbacked(b.text(), facts, SPINE));
        return out;
    }

    private static String fingerprint(FoundingRecord.Result r) {
        StringBuilder b = new StringBuilder();
        r.figures().forEach(f -> b.append(f.id).append(f.name()).append(f.role).append(f.site).append(f.deceased).append(';'));
        r.sites().forEach(x -> b.append(x).append(';'));
        r.events().forEach(x -> b.append(x).append(';'));
        return b.toString();
    }

    @Test
    void sameSeedAndAccountsGiveSameRecordAndBooks() {
        FoundingRecord.Result a = FoundingRecord.fromLedger(2027L, FIXTURE);
        FoundingRecord.Result b = FoundingRecord.fromLedger(2027L, FIXTURE);
        assertEquals(fingerprint(a), fingerprint(b));
        assertEquals(
                LoreBooks.write(a).stream().map(LoreBooks.Book::toJson).toList(),
                LoreBooks.write(b).stream().map(LoreBooks.Book::toJson).toList());
    }

    @Test
    void fixtureBooksPassWordingUnbackedAndTowerTellsChronicleFall() {
        FoundingRecord.Result r = FoundingRecord.fromLedger(2027L, FIXTURE);
        List<LoreBooks.Book> books = LoreBooks.write(r);
        List<String> facts = allFacts(FIXTURE);

        assertEquals(5, books.size(), "Foundry archive plus one book per mapped ledger site");
        assertEquals(books.size(), books.stream().map(LoreBooks.Book::id).distinct().count());
        for (LoreBooks.Book b : books) {
            assertTrue(b.id().startsWith("exile_legends:record/"));
            assertFalse(b.text().isBlank());
            assertTrue(b.toJson().startsWith("{\"id\":"));
            assertFalse(b.toJson().contains("\n"));
            assertEquals(List.of(), problems(b, facts), "unbacked wording in " + b.id() + ": " + b.text());
        }

        LoreBooks.Book tower = books.stream().filter(b -> b.title().contains("Bellmere Watch")).findFirst().orElseThrow();
        assertTrue(tower.text().contains("Razed in the autumn, 12 years before the Fall."), tower.text());
        assertTrue(tower.text().contains(FALLEN_TOWER.lines().get(0)), "tower book and Chronicle tell the same fall");
        assertEquals("Oren of House Bram", r.founderOf(4).name(), "village founder comes from the ledger's elder");
        assertEquals("\"a\\\"b\\nc\"", LoreBooks.q("a\"b\nc"));
    }

    @Test
    void theGroveBookTellsTheLedgersPlacesAndNothingElse() {
        FoundingRecord.Result r = FoundingRecord.fromLedger(2027L, FIXTURE);
        LoreBooks.Book grove = LoreBooks.grove(r).orElseThrow();
        assertEquals(LoreBooks.GROVE_RECORD, grove.id());
        assertEquals(null, grove.home(), "the Grove holds its copy from the day it is built; no shelf waits for it");
        assertTrue(grove.text().contains("Bellmere Watch"), grove.text());
        assertTrue(grove.text().contains("Razed in the autumn, 12 years before the Fall."), grove.text());
        assertTrue(grove.text().contains(FALLEN_TOWER.lines().get(0)), "the Grove's book and the Chronicle tell the same fall");
        assertEquals(List.of(), problems(grove, allFacts(FIXTURE)), grove.text());
        assertFalse(grove.toJson().contains("\n"));
        assertTrue(LoreBooks.grove(FoundingRecord.fromLedger(42L, List.of())).isEmpty(), "an empty ledger has nothing to tell");
    }

    /** #3462: the Grove's tally is Urun written from this world's ledger, a page a line, as Core's tongue books hold it. */
    @Test
    void theGroveTallyIsUrunFromTheLedger() throws java.io.IOException {
        java.nio.file.Path tongue = java.nio.file.Path.of(
                "../exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json");
        String urun = java.nio.file.Files.readString(tongue);
        FoundingRecord.Result r = FoundingRecord.fromLedger(2027L, FIXTURE);
        LoreBooks.Book tally = LoreBooks.groveTally(r, urun).orElseThrow();
        assertEquals(LoreBooks.GROVE_TALLY, tally.id());
        assertEquals("urun", tally.tongue());
        assertEquals(null, tally.home(), "the Grove holds its copy from the day it is built");
        assertTrue(tally.text().contains("Bellmere_Watch Silkat|Starfall tor|before gur|12 yenul|year kurash|burn eka|was."),
                tally.text());
        assertTrue(tally.toJson().contains("\"tongue\":\"urun\""), tally.toJson());
        assertFalse(LoreBooks.grove(r).orElseThrow().toJson().contains("\"tongue\""), "a book in our words names no tongue");
        assertTrue(LoreBooks.groveTally(FoundingRecord.fromLedger(42L, List.of()), urun).isEmpty(), "nothing to tell");
        assertTrue(LoreBooks.groveTally(r, "").isEmpty(), "no tongue file, no tally");
        assertTrue(LoreBooks.groveTally(r, "{").isEmpty(), "a damaged tongue file, no tally");
    }

    @Test
    void authoredStarfallSpineIsChronologicalBeforeTheWake() {
        FoundingRecord.Result r = FoundingRecord.fromLedger(42L, List.of());
        assertEquals(4, r.events().size());
        assertEquals("record_starfall", r.events().get(0).kind());
        assertEquals("record_ring_fell", r.events().get(1).kind());
        assertEquals("record_einhar_buried", r.events().get(2).kind());
        assertEquals("record_foundry_sealed", r.events().get(3).kind());
        assertEquals("On the 7th of Reaping, year 1 of the Fall", ChronicleText.when(r.events().get(0).day()));
        long last = Long.MIN_VALUE;
        for (FoundingRecord.Event e : r.events()) {
            assertTrue(e.day() < 0);
            assertTrue(e.day() >= last);
            last = e.day();
            assertTrue(e.yearBefore() >= 1 && e.yearBefore() <= FoundingRecord.YEARS);
            assertTrue(ChronicleText.when(e.day()).contains(" of the Fall"));
        }
        List<LoreBooks.Book> books = LoreBooks.write(r);
        assertEquals(1, books.size(), "empty ledger still yields the authored Foundry Archive");
        assertEquals(List.of(), problems(books.get(0), List.of()), books.get(0).text());
    }

    @Test
    void seededHistoryBooksHaveNoUnbackedWording() throws IOException {
        assertTrue(Files.isDirectory(NAMING), "Peoples naming dir: " + NAMING.toAbsolutePath());
        assertTrue(Files.isDirectory(REALM.resolve("peoples")), "Realm peoples dir: " + REALM.toAbsolutePath());
        Peoples names = Peoples.load(NAMING);
        List<People> peoples = new ArrayList<>();
        try (Stream<Path> files = Files.list(REALM.resolve("peoples"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                peoples.add(People.read(Json.parse(Files.readString(p))));
            }
        }
        Prehistory.Ages ages = Prehistory.Ages.read(Json.parse(Files.readString(REALM.resolve("ages.json"))));
        LandSurvey survey = smallSurvey();
        int totalSiteBooks = 0;

        for (long seed : new long[] {1L, 7L, 42L}) {
            SimService.Spec spec = Prehistory.spec(seed, survey, peoples, names, ages);
            RealmState genesis = Prehistory.genesis(spec);
            List<RealmEvent> all = new ArrayList<>();
            History.Outcome end = History.run(genesis, Genesis.world(spec.lands(), genesis, spec.config()),
                    spec.config(), 120, (res, x) -> all.addAll(res.events()));
            StoryWorld world = new StoryWorld(end.state(), end.world(), spec.config(), all);
            Annals annals = new Annals(genesis, spec.lands(), spec.config(), -120);
            Map<Integer, List<String>> lines = new HashMap<>();
            for (RealmEvent e : all) {
                annals.tell(e, 30).ifPresent(t -> e.head().site().ifPresent(s ->
                        lines.computeIfAbsent(s.v(), k -> new ArrayList<>()).add(annals.date(e.turn()) + ", " + t)));
            }
            LedgerNames ledgerNames = new LedgerNames(world, names, seed, -120, FoundingRecordTest::season);
            List<SiteAccount> accounts = SiteAccounts.of(world, ledgerNames, lines);
            List<String> facts = allFacts(accounts);

            FoundingRecord.Result record = FoundingRecord.fromLedger(seed, accounts);
            List<LoreBooks.Book> books = LoreBooks.write(record);
            assertTrue(books.size() > 1, "seed " + seed + " produced ledger site books");
            totalSiteBooks += books.size() - 1;
            for (LoreBooks.Book book : books) {
                assertEquals(List.of(), problems(book, facts),
                        "seed " + seed + " unbacked wording in " + book.id() + ": " + book.text());
            }
        }
        assertTrue(totalSiteBooks >= 3, "seeded histories generated multiple ledger-backed site books");
    }

    private static String season(int turn) {
        return "the " + SEASONS[Math.floorMod(turn, 4)] + " of year " + turn / StoryWorld.TURNS_A_YEAR;
    }

    /** A small 24-land four-ring survey for fast pure-Java history runs. */
    private static LandSurvey smallSurvey() {
        List<String> rings = List.of("settling", "frontier", "hardlands", "outlands");
        String[] kinds = {"plain", "forest", "ridge", "marsh"};
        int n = 24;
        List<Land> lands = new ArrayList<>(n);
        List<LandSurvey.Spot> middles = new ArrayList<>(n);
        List<List<LandSurvey.Spot>> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int ring = i / 6;
            List<Land.Link> links = new ArrayList<>();
            links.add(Land.Link.open(new LandId((i + 1) % n)));
            links.add(Land.Link.open(new LandId((i + n - 1) % n)));
            if (i + 6 < n) links.add(Land.Link.open(new LandId(i + 6)));
            if (i - 6 >= 0) links.add(Land.Link.open(new LandId(i - 6)));
            List<Land.SiteSlot> free = List.of(new Land.SiteSlot(0, kinds[i % kinds.length]),
                    new Land.SiteSlot(1, kinds[(i + 1) % kinds.length]));
            int x = (i % 6) * 400;
            int z = ring * 400;
            lands.add(new Land(new LandId(i), "land_" + i, "Land" + i, ring, kinds[i % kinds.length], 28,
                    links, free, List.of()));
            middles.add(new LandSurvey.Spot(x, z));
            slots.add(List.of(new LandSurvey.Spot(x + 40, z), new LandSurvey.Spot(x, z + 40)));
        }
        return new LandSurvey(lands, middles, slots, rings);
    }
}
