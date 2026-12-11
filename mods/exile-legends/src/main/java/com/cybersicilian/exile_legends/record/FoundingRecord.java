package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.realm.model.Site.Kind;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Founding Record (docs/lore-generation.md rule 4 &amp; § The fixed spine; #3277): the history's last sixty years
 * before the Wake, read from the realm ledger's {@link SiteAccount}s rather than simulated at random. Every survey
 * post, tuning tower, workshop and village is a ledger site, every figure is a ledger person named in those accounts,
 * and every tower fall or siege is the Chronicle's own line from {@code Prehistory.Teller}. Only the authored Starfall
 * spine (Starfall Night, the Tolling Ring's fall, Einhar's burial, and the sealing of the Foundry) is added on top.
 * No {@code Random} is used anywhere: the same seed and ledger accounts always yield the same Record.
 */
public final class FoundingRecord {
    private static final Reckoning CALENDAR = Reckonings.FALL;
    /** Years 1 to 60 of the Fall: the Wake comes in year 61. */
    public static final int YEARS = (int) (Reckonings.WAKE_YEAR - 1);
    public static final int DAYS_PER_YEAR = CALENDAR.yearDays();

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

    /** The places the Record names. Slot 0 is always the Foundry; every other slot is a ledger site. */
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
        /** Years before the Wake this figure was born, or 0 when unrecorded by the ledger. */
        public final int bornYear;
        /** Years before the Wake this figure died; 0 when unknown or alive. */
        public int diedYear;
        /** True when recorded among a site's dead in the ledger. */
        public boolean deceased;
        /** True once they went down into the Foundry; kept for saved worlds. */
        public boolean wentToFoundry;
        /** The Record site slot this figure belongs to, or -1. */
        public int site = -1;

        Figure(int id, String given, String family, Role role, Faction faction, int bornYear) {
            this.id = id;
            this.given = given;
            this.family = family;
            this.role = role;
            this.faction = faction;
            this.bornYear = bornYear;
        }

        public String name() { return family.isEmpty() ? given : given + " " + family; }

        /** A stable id for Chronicle entries, so {@code Chronicle.about(uuid)} finds a figure's life. */
        public UUID uuid(long seed) {
            return UUID.nameUUIDFromBytes(("exile_legends:record:" + seed + ":" + id).getBytes(StandardCharsets.UTF_8));
        }

        /** What became of them, for the cast list (never invents an unbacked year). */
        public String fate() {
            if (diedYear > 0) return "died " + diedYear + (diedYear == 1 ? " year" : " years") + " before the Wake";
            if (deceased) return "fell before the Wake";
            if (wentToFoundry) return "went down into the Foundry";
            return "remembered in the ledger";
        }
    }

    public record Relation(int a, int b, RelationKind kind) {}

    public record Site(int id, SiteKind kind, String name) {}

    /** One authored Starfall spine event. */
    public record Event(long day, String kind, List<Integer> figures, int site, Map<String, String> args, boolean major) {
        public Event {
            figures = List.copyOf(figures);
            args = Collections.unmodifiableMap(new LinkedHashMap<>(args));
        }

        public int yearBefore() { return (int) -Math.floorDiv(day, DAYS_PER_YEAR); }
    }

    /**
     * The built Founding Record: ledger figures, ledger sites, their backing {@link SiteAccount}s (keyed by Record
     * site id), and the authored Starfall spine events.
     */
    public record Result(long seed, List<Figure> figures, List<Relation> relations, List<Site> sites,
                         List<Event> events, Map<Integer, SiteAccount> accounts) {
        public Result {
            figures = List.copyOf(figures);
            relations = List.copyOf(relations);
            sites = List.copyOf(sites);
            events = List.copyOf(events);
            accounts = Collections.unmodifiableMap(new LinkedHashMap<>(accounts));
        }

        public Figure figure(int id) { return figures.get(id); }

        public Site site(int id) { return id < 0 || id >= sites.size() ? null : sites.get(id); }

        public Optional<SiteAccount> accountOf(int siteId) { return Optional.ofNullable(accounts.get(siteId)); }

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

    private FoundingRecord() {}

    /**
     * Builds the Founding Record purely from the realm ledger's {@link SiteAccount}s and the authored Starfall spine.
     * Pure and deterministic; uses no {@code Random}.
     */
    public static Result fromLedger(long seed, List<SiteAccount> ledgerAccounts) {
        List<Site> sites = new ArrayList<>();
        Map<Integer, SiteAccount> bySlot = new LinkedHashMap<>();
        List<Figure> figures = new ArrayList<>();
        Map<String, Figure> byName = new LinkedHashMap<>();

        int foundry = 0;
        sites.add(new Site(foundry, SiteKind.FOUNDRY, "the Foundry"));

        List<SiteAccount> ordered = new ArrayList<>(ledgerAccounts);
        ordered.sort(Comparator.comparingInt(SiteAccount::site));
        for (SiteAccount a : ordered) {
            SiteKind kind = mapKind(a.kind());
            if (kind == null || a.name().isBlank()) continue;
            int slotId = sites.size();
            sites.add(new Site(slotId, kind, a.name()));
            bySlot.put(slotId, a);
            Faction faction = kind == SiteKind.VILLAGE ? Faction.SURVIVOR : Faction.ORDER;
            Role role = roleFor(kind);
            a.elder().ifPresent(name -> recordFigure(figures, byName, name, role, faction, slotId, false));
            a.keeper().ifPresent(name -> recordFigure(figures, byName, name, role, faction, slotId, false));
            for (String dead : a.dead()) {
                recordFigure(figures, byName, dead, role, faction, slotId, true);
            }
        }

        List<Event> events = spineEvents(foundry);
        return new Result(seed, figures, List.of(), sites, events, bySlot);
    }

    /** Maps a realm ledger {@link Kind} to its Founding Record slot kind, or null for non-Record kinds (roads, tombs). */
    public static SiteKind mapKind(Kind kind) {
        return switch (kind) {
            case WATCHTOWER -> SiteKind.TUNING_TOWER;
            case ORDER_HOUSE, SHRINE -> SiteKind.SURVEY_POST;
            case MINE, VAULT -> SiteKind.WORKSHOP;
            case HAMLET, SEAT -> SiteKind.VILLAGE;
            default -> null;
        };
    }

    private static Role roleFor(SiteKind kind) {
        return switch (kind) {
            case TUNING_TOWER -> Role.BELL_TUNER;
            case SURVEY_POST -> Role.KEEPER;
            case WORKSHOP -> Role.SMITH;
            case VILLAGE -> Role.FOUNDER;
            case FOUNDRY -> Role.ARCHIVIST;
        };
    }

    private static void recordFigure(List<Figure> figures, Map<String, Figure> byName, String fullName,
                                     Role role, Faction faction, int siteId, boolean dead) {
        String clean = fullName == null ? "" : fullName.trim();
        if (clean.isEmpty()) return;
        Figure existing = byName.get(clean);
        if (existing != null) {
            if (dead) existing.deceased = true;
            if (existing.site < 0) existing.site = siteId;
            return;
        }
        int space = clean.indexOf(' ');
        String given = space < 0 ? clean : clean.substring(0, space);
        String family = space < 0 ? "" : clean.substring(space + 1);
        Figure f = new Figure(figures.size(), given, family, role, faction, 0);
        f.site = siteId;
        f.deceased = dead;
        figures.add(f);
        byName.put(clean, f);
    }

    /**
     * The authored Starfall spine (docs/lore/history.md, docs/grove-of-einhar.md): fixed canonical events only,
     * with no rolled names or invented counts.
     */
    private static List<Event> spineEvents(int foundry) {
        List<Event> out = new ArrayList<>(4);
        long starfall = CALENDAR.feastDay("starfall_night", 1);
        out.add(new Event(starfall, "record_starfall", List.of(), foundry, Map.of(), true));
        out.add(new Event(starfall, "record_ring_fell", List.of(), foundry, Map.of(), true));
        int seasonDays = CALENDAR.monthsPerSeason() * CALENDAR.daysPerMonth();
        long einharDay = CALENDAR.yearStart(Reckonings.WAKE_YEAR - 2) + 2L * seasonDays + seasonDays / 2;
        out.add(new Event(einharDay, "record_einhar_buried", List.of(), foundry, Map.of("place", "Grove of Einhar"), true));
        long sealDay = CALENDAR.yearStart(Reckonings.WAKE_YEAR - 1) + 3L * seasonDays + seasonDays / 2;
        out.add(new Event(sealDay, "record_foundry_sealed", List.of(), foundry, Map.of(), true));
        out.sort(Comparator.comparingLong(Event::day));
        return out;
    }
}
