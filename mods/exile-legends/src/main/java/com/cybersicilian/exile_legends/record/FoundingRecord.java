package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.Sex;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The Founding Record (Living world tab, idea 7): a seeded, pure simulation of the sixty years before the first wake.
 * The old artificer order watches the Starfall's aftermath from survey posts and tuning towers; towers fall, posts are
 * left, survivors found villages, and the order goes down into the Foundry until the last of them seal it. No
 * Minecraft types and no wall clock: the same seed and peoples give the same Record, figure for figure.
 *
 * <p>Years count back: year 60 is the Starfall, year 1 the year before the Wake. Days are the calendar's
 * (docs/calendar.md): the Starfall falls on Starfall Night of year 1 of the Fall, and year {@code y} back is year
 * {@code 61 - y} of the Fall, so {@code ChronicleText.when} dates every line in the Reckoning.
 */
public final class FoundingRecord {
    private static final Reckoning CALENDAR = Reckonings.FALL;
    /** Years 1 to 60 of the Fall: the Wake comes in year 61. */
    public static final int YEARS = (int) (Reckonings.WAKE_YEAR - 1);
    public static final int DAYS_PER_YEAR = CALENDAR.yearDays();
    /** Most people the order keeps at once; recruiting stops above it. */
    static final int ORDER_CAP = 16;
    static final int VILLAGE_CAP = 5;

    public enum Faction { ORDER, SURVIVOR }

    public enum Role {
        KEEPER("keeper of a survey post"), BELL_TUNER("bell-tuner"), FOUNDER("founder"), ARCHIVIST("archivist"),
        SMITH("smith"), WANDERER("wanderer");

        public final String title;

        Role(String title) { this.title = title; }

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum RelationKind {
        MENTOR, SIBLING, RIVAL, SPOUSE;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** The places the Record names. Every slot but the Foundry starts unbound (see RecordSites). */
    public enum SiteKind {
        SURVEY_POST("survey post"), TUNING_TOWER("tuning tower"), WORKSHOP("workshop"), VILLAGE("village"),
        FOUNDRY("Foundry");

        public final String noun;

        SiteKind(String noun) { this.noun = noun; }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static SiteKind byId(String id) {
            for (SiteKind k : values()) if (k.id().equals(id)) return k;
            return null;
        }
    }

    public static final class Figure {
        public final int id;
        public final String given;
        public final String family;
        public Role role;
        public final Faction faction;
        /** Years before the Wake this figure was born. */
        public final int bornYear;
        /** Years before the Wake this figure died; 0 while alive at the Wake (or gone into the Foundry). */
        public int diedYear;
        /** True once they went down into the Foundry; they never come back up in the Record. */
        public boolean wentToFoundry;
        /** The site this figure keeps or founded, or -1. */
        public int site = -1;
        /** The year they enter the Record; nothing else happens to them until the year after. */
        int joined;

        Figure(int id, String given, String family, Role role, Faction faction, int bornYear) {
            this.id = id;
            this.given = given;
            this.family = family;
            this.role = role;
            this.faction = faction;
            this.bornYear = bornYear;
        }

        public String name() { return given + " " + family; }

        public boolean aliveIn(int year) { return year <= bornYear && (diedYear == 0 || year > diedYear) && !wentToFoundry; }

        /** Alive and in the Record since before this year. */
        boolean settled(int year) { return aliveIn(year) && joined > year; }

        public int age(int year) { return bornYear - year; }

        /** A stable id for Chronicle entries, so {@code Chronicle.about(uuid)} finds a figure's life. */
        public UUID uuid(long seed) {
            return UUID.nameUUIDFromBytes(("exile_legends:record:" + seed + ":" + id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        /** What became of them, for the cast list. */
        public String fate() {
            if (diedYear > 0) return "died " + diedYear + (diedYear == 1 ? " year" : " years") + " before the Wake";
            if (wentToFoundry) return "went down into the Foundry";
            return "alive at the Wake";
        }
    }

    public record Relation(int a, int b, RelationKind kind) {}

    public record Site(int id, SiteKind kind, String name) {}

    /** One event. {@code args} are template args (who, other, place, ...); figures are ids into the cast. */
    public record Event(long day, String kind, List<Integer> figures, int site, Map<String, String> args, boolean major) {
        public Event {
            figures = List.copyOf(figures);
            args = Collections.unmodifiableMap(new LinkedHashMap<>(args));
        }

        public int yearBefore() { return (int) -Math.floorDiv(day, DAYS_PER_YEAR); }
    }

    public record Result(long seed, List<Figure> figures, List<Relation> relations, List<Site> sites, List<Event> events) {
        public Figure figure(int id) { return figures.get(id); }

        public Site site(int id) { return id < 0 ? null : sites.get(id); }

        public List<Relation> relationsOf(int figure) {
            List<Relation> out = new ArrayList<>();
            for (Relation r : relations) if (r.a == figure || r.b == figure) out.add(r);
            return out;
        }

        /** The figure who founded a village site, or null. */
        public Figure founderOf(int siteId) {
            for (Figure f : figures) if (f.site == siteId && f.role == Role.FOUNDER) return f;
            return null;
        }
    }

    private static final String[] DEATHS = {"in their sleep", "of the lung-cough", "in the hard winter",
            "of a fever no one could name", "of old age, with the bells still in their ears", "of a fall in the cut"};
    private static final String[] ACCIDENTS = {"when a cart went over on the ridge road", "in a rockfall below the post",
            "crossing the river in the thaw", "when a kiln burst"};
    private static final String[] MATTERS = {"the reading of the bells", "a debt of tin", "the right to the eastern post",
            "whether the Starfall would come again", "the keeping of the archive", "a broken apprenticeship",
            "the price of salt"};
    private static final String[] LEAVE_REASONS = {"when its lamp's cell ran dry", "after the well went bad",
            "when the line to the Foundry went quiet", "after a winter with no supply cart", "when the chart table split"};

    private final Random rng;
    private final Peoples peoples;
    private final long seed;
    private final List<Figure> figures = new ArrayList<>();
    private final List<Relation> relations = new ArrayList<>();
    private final List<Site> sites = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();
    private final Set<Integer> fallenTowers = new HashSet<>();
    private final Set<Integer> leftSites = new HashSet<>();
    private final Set<String> usedNames = new HashSet<>();
    private final Set<String> usedPlaces = new HashSet<>();
    private int foundry;
    private int currentYear = YEARS + 1;

    private FoundingRecord(long seed, Peoples peoples) {
        this.seed = seed;
        this.rng = new Random(seed ^ 0x5EEDF00DL);
        this.peoples = peoples;
    }

    /** Runs the whole simulation. Pure and fast (well under a millisecond per year); safe off the main thread. */
    public static Result generate(long seed, Peoples peoples) {
        FoundingRecord r = new FoundingRecord(seed, peoples);
        r.run();
        List<Event> byDay = new ArrayList<>(r.events);
        byDay.sort(java.util.Comparator.comparingLong(Event::day));   // stable: same-day events keep their order
        return new Result(seed, List.copyOf(r.figures), List.copyOf(r.relations), List.copyOf(r.sites), List.copyOf(byDay));
    }

    private void run() {
        foundry = site(SiteKind.FOUNDRY, "the Foundry");
        // The order as it stood when the Starfall came: two of each craft, three posts.
        Role[] first = {Role.ARCHIVIST, Role.ARCHIVIST, Role.KEEPER, Role.KEEPER, Role.KEEPER, Role.BELL_TUNER,
                Role.BELL_TUNER, Role.SMITH, Role.SMITH, Role.KEEPER};
        List<Figure> founders = new ArrayList<>();
        for (Role role : first) founders.add(person(role, Faction.ORDER, YEARS + 18 + rng.nextInt(30), null));
        // Canon (docs/lore/history.md): the stars came down on Starfall Night of year 1, and the great bell with them.
        long starfall = CALENDAR.feastDay("starfall_night", 1);
        eventOn(starfall, "record_starfall", List.of(), foundry, Map.of("count", String.valueOf(founders.size())), true);
        eventOn(starfall, "record_ring_fell", List.of(), foundry, Map.of(), true);
        for (Figure f : founders) {
            if (f.role == Role.KEEPER || f.role == Role.BELL_TUNER || f.role == Role.SMITH) {
                f.site = site(kindFor(f.role), null);
                // after the Starfall, which is late in the summer: the autumn or winter of year 1
                event(YEARS, 2 + rng.nextInt(2), raisedKind(f.role), List.of(f.id), f.site,
                        args("who", f.name()), false);
            } else {
                f.site = foundry;
            }
        }
        for (int year = YEARS - 1; year >= 2; year--) year(year);
        ensureEachHappened();
        // Canon (docs/grove-of-einhar.md): the last woodward was buried under his first oak in the autumn of year 59.
        // A fixed day, drawn from no dice, so every seed's own history stays as it was.
        int seasonDays = CALENDAR.monthsPerSeason() * CALENDAR.daysPerMonth();
        eventOn(CALENDAR.yearStart(Reckonings.WAKE_YEAR - 2) + 2L * seasonDays + seasonDays / 2, "record_einhar_buried",
                List.of(), foundry, Map.of("place", "Grove of Einhar"), true);
        List<Figure> order = living(1, Faction.ORDER);
        for (Figure f : order) f.wentToFoundry = true;
        event(1, 3, "record_foundry_sealed", ids(order), foundry, Map.of("count", String.valueOf(order.size())), true);
    }

    private void year(int year) {
        currentYear = year;
        double late = 1.0 - (double) year / YEARS;   // 0 at the Starfall, 1 at the Wake
        if (villages() < VILLAGE_CAP && rng.nextDouble() < 0.2) {
            List<Figure> wanderers = living(year, null).stream().filter(f -> f.role == Role.WANDERER && f.age(year) >= 20).toList();
            if (!wanderers.isEmpty()) found(year, wanderers.get(rng.nextInt(wanderers.size())));
        }
        // Recruits, more of them early while the order still had hope.
        if (living(year, Faction.ORDER).size() < ORDER_CAP && rng.nextDouble() < 0.45 - 0.3 * late) recruit(year);
        // Survivors come out of the wilds.
        if (year < YEARS - 4 && rng.nextDouble() < 0.35) {
            Figure s = person(Role.WANDERER, Faction.SURVIVOR, year + 16 + rng.nextInt(25), maybeSibling(year));
            event(year, rng.nextInt(4), "record_survivor_came", List.of(s.id), -1, args("who", s.name()), false);
        }
        if (rng.nextDouble() < 0.22) marry(year);
        if (rng.nextDouble() < 0.12) rivalry(year);
        for (Figure f : living(year, Faction.ORDER)) {
            if (f.role == Role.BELL_TUNER && f.site >= 0 && !fallenTowers.contains(f.site)
                    && rng.nextDouble() < 0.03 + 0.06 * late) towerFalls(year, f);
        }
        for (Figure f : living(year, Faction.ORDER)) {
            if (f.role == Role.KEEPER && f.site >= 0 && !leftSites.contains(f.site)
                    && rng.nextDouble() < 0.02 + 0.08 * late) abandon(year, f);
        }
        if (late > 0.55) {
            for (Figure f : living(year, Faction.ORDER)) {
                if (f.site != foundry && rng.nextDouble() < 0.06 * late) leaveForFoundry(year, f);
            }
        }
        for (Figure f : living(year, null)) {
            int age = f.age(year);
            if (age > 58 && rng.nextDouble() < (age - 58) * 0.035) die(year, f, pick(DEATHS));
            else if (age >= 16 && rng.nextDouble() < 0.008) die(year, f, pick(ACCIDENTS));
        }
    }

    /** Some stories are the Record's spine; when the dice skipped one, it happens late instead. */
    private void ensureEachHappened() {
        if (fallenTowers.isEmpty()) {
            Figure tuner = living(3, Faction.ORDER).stream().filter(f -> f.role == Role.BELL_TUNER && f.site >= 0
                    && sites.get(f.site).kind() == SiteKind.TUNING_TOWER).findFirst().orElse(null);
            if (tuner != null) {
                towerFalls(3, tuner);
            } else {
                for (Site s : sites) {
                    if (s.kind() != SiteKind.TUNING_TOWER) continue;
                    fallenTowers.add(s.id());
                    Map<String, String> a = args("who", "no one");
                    a.put("fate", "was left to hear it");
                    event(3, rng.nextInt(4), "record_tower_fell", List.of(), s.id(), a, false);
                    break;
                }
            }
        }
        if (leftSites.stream().noneMatch(s -> sites.get(s).kind() == SiteKind.SURVEY_POST)) {
            living(3, null).stream().filter(f -> f.role == Role.KEEPER && f.site >= 0
                    && sites.get(f.site).kind() == SiteKind.SURVEY_POST).findFirst().ifPresent(f -> abandon(3, f));
        }
        if (villages() == 0) {
            Figure w = living(2, null).stream().filter(f -> f.role == Role.WANDERER).findFirst()
                    .orElseGet(() -> person(Role.WANDERER, Faction.SURVIVOR, 30, null));
            found(2, w);
        }
        if (events.stream().noneMatch(e -> e.kind().equals("record_left_for_foundry"))) {
            living(2, Faction.ORDER).stream().filter(f -> f.site != foundry).findFirst().ifPresent(f -> leaveForFoundry(2, f));
        }
    }

    private void recruit(int year) {
        Role[] crafts = {Role.KEEPER, Role.BELL_TUNER, Role.SMITH, Role.ARCHIVIST, Role.KEEPER};
        Role role = crafts[rng.nextInt(crafts.length)];
        Figure n = person(role, Faction.ORDER, year + 15 + rng.nextInt(8), maybeSibling(year));
        List<Figure> same = living(year, Faction.ORDER).stream().filter(f -> f.role == role && f != n && f.age(year) >= 30).toList();
        List<Figure> any = same.isEmpty() ? living(year, Faction.ORDER).stream().filter(f -> f != n && f.age(year) >= 30).toList() : same;
        Figure mentor = any.isEmpty() ? null : any.get(rng.nextInt(any.size()));
        if (mentor != null) relations.add(new Relation(mentor.id, n.id, RelationKind.MENTOR));
        if (role == Role.ARCHIVIST) {
            n.site = foundry;
        } else if (mentor != null && mentor.role == role && mentor.site >= 0 && rng.nextBoolean()) {
            n.site = mentor.site;   // apprenticed at the master's own post
        } else {
            n.site = site(kindFor(role), null);
        }
        int season = rng.nextInt(3);
        Map<String, String> a = args("who", n.name());
        a.put("role", role.title);
        a.put("mentor", mentor == null ? "no one in particular" : mentor.name());
        event(year, season, "record_joined", mentor == null ? List.of(n.id) : List.of(n.id, mentor.id), n.site, a, false);
        if (role != Role.ARCHIVIST && (mentor == null || n.site != mentor.site)) {
            event(year, season + 1, raisedKind(role), List.of(n.id), n.site, args("who", n.name()), false);
        }
    }

    private Figure maybeSibling(int year) {
        if (rng.nextDouble() >= 0.25) return null;
        List<Figure> alive = living(year, null);
        return alive.isEmpty() ? null : alive.get(rng.nextInt(alive.size()));
    }

    private void marry(int year) {
        List<Figure> free = living(year, null).stream()
                .filter(f -> f.age(year) >= 20 && f.age(year) <= 55 && !has(f.id, RelationKind.SPOUSE)).toList();
        if (free.size() < 2) return;
        Figure a = free.get(rng.nextInt(free.size()));
        Figure b = free.get(rng.nextInt(free.size()));
        if (a == b || related(a.id, b.id)) return;
        relations.add(new Relation(a.id, b.id, RelationKind.SPOUSE));
        int at = a.site >= 0 ? a.site : b.site;
        Map<String, String> m = two(a, b);
        if (at < 0) m.put("place", "a wayside camp");
        event(year, rng.nextInt(4), "record_married", List.of(a.id, b.id), at, m, false);
    }

    private void rivalry(int year) {
        List<Figure> alive = living(year, null).stream().filter(f -> f.age(year) >= 18).toList();
        if (alive.size() < 2) return;
        Figure a = alive.get(rng.nextInt(alive.size()));
        Figure b = alive.get(rng.nextInt(alive.size()));
        if (a == b || related(a.id, b.id)) return;
        relations.add(new Relation(a.id, b.id, RelationKind.RIVAL));
        Map<String, String> m = two(a, b);
        m.put("matter", pick(MATTERS));
        event(year, rng.nextInt(4), "record_rivalry", List.of(a.id, b.id), -1, m, false);
    }

    private void towerFalls(int year, Figure tuner) {
        fallenTowers.add(tuner.site);
        boolean dies = rng.nextBoolean();
        Map<String, String> a = args("who", tuner.name());
        a.put("fate", dies ? "was under the bell frame" : "walked away from the rubble and never went back");
        event(year, rng.nextInt(4), "record_tower_fell", List.of(tuner.id), tuner.site, a, dies);
        int at = tuner.site;
        if (dies) {
            tuner.diedYear = year;
        } else {
            tuner.role = Role.WANDERER;
            tuner.site = -1;
        }
        for (Figure f : figures) if (f != tuner && f.site == at && f.aliveIn(year)) f.site = -1;
    }

    private void abandon(int year, Figure keeper) {
        leftSites.add(keeper.site);
        Map<String, String> a = args("who", keeper.name());
        a.put("why", pick(LEAVE_REASONS));
        event(year, rng.nextInt(4), "record_post_abandoned", List.of(keeper.id), keeper.site, a, false);
        keeper.role = Role.WANDERER;
        keeper.site = -1;
    }

    private void found(int year, Figure founder) {
        founder.role = Role.FOUNDER;
        founder.site = site(SiteKind.VILLAGE, null);
        int with = 3 + rng.nextInt(9);
        Map<String, String> a = args("who", founder.name());
        a.put("count", String.valueOf(with));
        event(year, rng.nextInt(4), "record_village_founded", List.of(founder.id), founder.site, a, true);
        // A wanderer or two settles with them.
        for (Figure f : living(year, null)) {
            if (f != founder && f.role == Role.WANDERER && f.site < 0 && rng.nextDouble() < 0.4) f.site = founder.site;
        }
    }

    private void leaveForFoundry(int year, Figure f) {
        Map<String, String> a = args("who", f.name());
        Site from = f.site >= 0 ? sites.get(f.site) : null;
        a.put("from", from == null ? "the roads" : from.name());
        event(year, rng.nextInt(4), "record_left_for_foundry", List.of(f.id), foundry, a, false);
        f.wentToFoundry = true;
    }

    private void die(int year, Figure f, String how) {
        f.diedYear = year;
        Map<String, String> a = args("who", f.name());
        a.put("how", how);
        a.put("role", f.role.title);
        boolean major = f.role == Role.FOUNDER || f.id < 10;   // founders, and the order as the Starfall found it
        event(year, rng.nextInt(4), "record_died", List.of(f.id), f.site, a, major);
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    private Figure person(Role role, Faction faction, int bornYear, Figure siblingOf) {
        // The order's people carry its names (population "order": Artificer, some Starwatch); survivors are Settlers.
        Peoples.Heritage h = peoples.heritage(faction == Faction.ORDER ? "order" : "survivors", rng).orElse(null);
        String given, family;
        int tries = 0;
        do {
            Sex sex = Sex.of(rng.nextBoolean());
            given = h == null ? "" : peoples.word(h, "given", sex, rng);
            family = siblingOf != null ? siblingOf.family : h == null ? "" : peoples.word(h, "family", sex, rng);
            if (given.isEmpty()) given = "Nameless";
        } while (!usedNames.add(given + " " + family) && ++tries < 20);
        Figure f = new Figure(figures.size(), given, family, role, faction, bornYear);
        f.joined = currentYear;
        figures.add(f);
        if (siblingOf != null) relations.add(new Relation(siblingOf.id, f.id, RelationKind.SIBLING));
        return f;
    }

    private String pick(String[] from) {
        return from[rng.nextInt(from.length)];
    }

    private int site(SiteKind kind, String fixedName) {
        String name = fixedName;
        if (name == null) {
            String place;
            int tries = 0;
            // Villages are the survivors' and take Settler names; posts, towers and workshops are the order's.
            String culture = kind == SiteKind.VILLAGE ? "settler" : "artificer";
            do {
                place = peoples.word(culture, "place", rng);
                if (place.isEmpty()) place = "Nameless";
            } while (!usedPlaces.add(place) && ++tries < 20);
            name = kind == SiteKind.VILLAGE ? place : "the " + place + " " + kind.noun;
        }
        sites.add(new Site(sites.size(), kind, name));
        return sites.size() - 1;
    }

    /**
     * An event on a random day of a season, {@code year} years before the Wake. Season 0 is spring; a season past
     * winter runs on into the next year (a post raised the season after its keeper joined).
     */
    private void event(int year, int season, String kind, List<Integer> who, int site, Map<String, String> args, boolean major) {
        int seasonDays = CALENDAR.monthsPerSeason() * CALENDAR.daysPerMonth();
        long start = CALENDAR.yearStart(Reckonings.WAKE_YEAR - year) + (long) season * seasonDays;
        eventOn(start + rng.nextInt(seasonDays), kind, who, site, args, major);
    }

    /** An event on a calendar day. */
    private void eventOn(long day, String kind, List<Integer> who, int site, Map<String, String> args, boolean major) {
        Map<String, String> a = new LinkedHashMap<>(args);
        if (site >= 0) {
            a.putIfAbsent("place", sites.get(site).name());
            a.put("site", sites.get(site).kind().id() + ":" + site);
        }
        events.add(new Event(day, kind, who, site, a, major));
    }

    private List<Figure> living(int year, Faction faction) {
        List<Figure> out = new ArrayList<>();
        for (Figure f : figures) if (f.settled(year) && (faction == null || f.faction == faction)) out.add(f);
        return out;
    }

    private int villages() {
        int n = 0;
        for (Site s : sites) if (s.kind() == SiteKind.VILLAGE) n++;
        return n;
    }

    private boolean has(int id, RelationKind kind) {
        for (Relation r : relations) if (r.kind == kind && (r.a == id || r.b == id)) return true;
        return false;
    }

    private boolean related(int a, int b) {
        for (Relation r : relations) if ((r.a == a && r.b == b) || (r.a == b && r.b == a)) return true;
        return false;
    }

    private static List<Integer> ids(List<Figure> fs) {
        List<Integer> out = new ArrayList<>();
        for (Figure f : fs) out.add(f.id);
        return out;
    }

    private static Map<String, String> args(String k, String v) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(k, v);
        return m;
    }

    private static Map<String, String> two(Figure a, Figure b) {
        Map<String, String> m = args("who", a.name());
        m.put("other", b.name());
        return m;
    }

    private static SiteKind kindFor(Role role) {
        return switch (role) {
            case KEEPER -> SiteKind.SURVEY_POST;
            case BELL_TUNER -> SiteKind.TUNING_TOWER;
            case SMITH -> SiteKind.WORKSHOP;
            default -> SiteKind.FOUNDRY;
        };
    }

    private static String raisedKind(Role role) {
        return switch (role) {
            case KEEPER -> "record_post_raised";
            case BELL_TUNER -> "record_tower_raised";
            default -> "record_workshop_raised";
        };
    }
}
