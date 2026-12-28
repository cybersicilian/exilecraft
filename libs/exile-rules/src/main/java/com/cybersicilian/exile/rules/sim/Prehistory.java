package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.RealmVersion;
import com.cybersicilian.exile.rules.realm.Tuning;
import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * What a new world's history is made from, and how it is told: the peoples and the survey in, a {@link SimService.Spec}
 * out; then the seasons back, as dated lines. The seasons end on the day the Wake's year opens.
 */
public final class Prehistory {
    private static final int SEASONS = Season.values().length;

    private Prehistory() {
    }

    /**
     * How long it ran, as its data file has it: years before and after the Fall, the Starfall's severity, the hops
     * between founding seats, how loud an event must be to be told, and the beasts' roster.
     */
    public record Ages(int before, int after, int starfall, int gap, int told, List<BeastKind> beasts) {
        public Ages {
            beasts = List.copyOf(beasts);
        }

        public static Ages read(Object json) {
            return (Ages) Tree.decode(json, Ages.class);
        }

        int turns() {
            return (before + after) * SEASONS;
        }

        /** The year of the Fall a season of history lay in (0 and below are before it). */
        public long year(int turn) {
            return Math.floorDiv(turn, SEASONS) - before + 1;
        }

        /**
         * The turn the season holding {@code day} is: the history ends on the turn the Wake's spring opens, and each
         * season the calendar passes after it is one more. The world has turned up to it once it reports this turn.
         */
        public int turnOn(Reckoning r, long day) {
            long year = r.date(day).year();
            return Math.toIntExact((year + before - 1) * SEASONS + r.season(day).ordinal());
        }

        /** The calendar day that season opened on. */
        public long day(Reckoning r, int turn) {
            return r.seasonStart(year(turn), Season.values()[Math.floorMod(turn, SEASONS)]);
        }
    }

    /**
     * A line of the history: what happened, on which calendar day, how loud, where, in which land, and the site it
     * happened at (empty when nowhere in particular), so a site's books can tell its lines (#1634).
     */
    public record Line(long day, String kind, String text, int salience, LandSurvey.Spot at, String place,
                       Optional<SiteId> site) {
    }

    public static SimService.Spec spec(long seed, LandSurvey survey, List<People> peoples, Peoples names, Ages ages) {
        SortedMap<CultureId, Culture> cultures = new TreeMap<>();
        List<Genesis.Quota> quotas = new ArrayList<>();
        for (People p : peoples.stream().sorted(Comparator.comparing(x -> x.culture().id())).toList()) {
            cultures.put(p.culture().id(), p.named(names, seed));
            if (p.houses() > 0) quotas.add(new Genesis.Quota(p.culture().id(), p.houses(), home(p, survey)));
        }
        TurnConfig config = new TurnConfig(RealmVersion.CURRENT, seed, cultures, Tuning.DEFAULTS, ages.beasts());
        return new SimService.Spec(config, survey.lands(), quotas, ages.gap(), ages.turns(),
                Optional.of(new SimService.Starfall(ages.before() * SEASONS, ages.starfall())));
    }

    private static Set<LandId> home(People p, LandSurvey survey) {
        if (!p.culture().landed() || p.rings().isEmpty()) return Set.of();
        Set<LandId> home = survey.lands().stream()
                .filter(l -> l.ring() < survey.rings().size() && p.rings().contains(survey.rings().get(l.ring())))
                .map(Land::id).collect(Collectors.toSet());
        if (home.isEmpty()) throw new IllegalArgumentException("no land in the rings of " + p.culture().id().v() + ": " + p.rings());
        return home;
    }

    /** The records the history began from, as the simulation made them. */
    public static RealmState genesis(SimService.Spec s) {
        return Genesis.build(s.lands(), Genesis.seats(s.lands(), s.quotas(), s.config(), s.gap()), s.config());
    }

    /** Reads the seasons in order and tells them, at the sites of the records they led to. */
    public static final class Teller {
        private final Annals annals;
        private final Map<SiteId, Site> sites;
        private final LandSurvey survey;
        private final Ages ages;
        private final Reckoning reckoning;

        /** Tells the history from its first season, at the sites it ends with. */
        public Teller(SimService.Spec spec, List<Site> sites, LandSurvey survey, Ages ages, Reckoning reckoning) {
            this(genesis(spec), spec, sites, survey, ages, reckoning);
        }

        /** Tells the seasons after the records {@code now}, as the world turns in play (#1423). */
        public Teller(RealmState now, SimService.Spec spec, LandSurvey survey, Ages ages, Reckoning reckoning) {
            this(now, spec, now.sites(), survey, ages, reckoning);
        }

        private Teller(RealmState from, SimService.Spec spec, List<Site> sites, LandSurvey survey, Ages ages, Reckoning reckoning) {
            annals = new Annals(from, spec.lands(), spec.config(), (int) ages.year(0));
            this.sites = sites.stream().collect(Collectors.toMap(Site::id, s -> s, (a, b) -> b, HashMap::new));
            this.survey = survey;
            this.ages = ages;
            this.reckoning = reckoning;
        }

        /** The heirlooms' cards (#1425): what a found heirloom carries, its title as told. */
        public Map<Integer, ArtifactCard> cards() {
            return annals.cards();
        }

        /** The heirlooms' generated runtime stats profiles (#3287), by artifact id. */
        public Map<Integer, ArtifactProfile> profiles() {
            return annals.profiles();
        }

        /** The heirlooms' titles told so far, to be {@link #recall}ed by a teller resumed later. */
        public Map<Integer, String> titles() {
            return annals.titles();
        }

        public Teller recall(Map<Integer, String> titles) {
            annals.recall(titles);
            return this;
        }

        public void resume(Map<Integer, ArtifactCard> saved, Map<Integer, ArtifactProfile> stats) {
            annals.resume(saved, stats);
        }

        public List<Line> tell(SimService.Past season) {
            List<Line> out = new ArrayList<>();
            for (RealmEvent e : season.events()) {
                if (e instanceof RealmEvent.SiteMade m) sites.put(m.site().id(), m.site());
                annals.tell(e, ages.told()).ifPresent(text -> out.add(new Line(ages.day(reckoning, e.turn()), e.key().value(),
                        text, e.salience(), e.head().site().map(sites::get).map(survey::at).orElseGet(() -> survey.middle(e.where())),
                        place(e.where()), e.head().site())));
            }
            return out;
        }

        private String place(LandId land) {
            return land.v() >= 0 && land.v() < survey.lands().size() ? survey.lands().get(land.v()).name() : "";
        }
    }
}
