package com.cybersicilian.exile.rules.sim;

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
        long year(int turn) {
            return Math.floorDiv(turn, SEASONS) - before + 1;
        }

        /** The calendar day that season opened on. */
        long day(Reckoning r, int turn) {
            return r.seasonStart(year(turn), Season.values()[Math.floorMod(turn, SEASONS)]);
        }
    }

    /** A line of the history: what happened, on which calendar day, how loud, and where. */
    public record Line(long day, String kind, String text, int salience, LandSurvey.Spot at) {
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

        public Teller(SimService.Spec spec, List<Site> sites, LandSurvey survey, Ages ages, Reckoning reckoning) {
            annals = new Annals(genesis(spec), spec.lands(), spec.config(), (int) ages.year(0));
            this.sites = sites.stream().collect(Collectors.toMap(Site::id, s -> s));
            this.survey = survey;
            this.ages = ages;
            this.reckoning = reckoning;
        }

        public List<Line> tell(SimService.Past season) {
            List<Line> out = new ArrayList<>();
            for (RealmEvent e : season.events()) {
                annals.tell(e, ages.told()).ifPresent(text -> out.add(new Line(ages.day(reckoning, e.turn()), e.key().value(),
                        text, e.salience(), e.head().site().map(sites::get).map(survey::at).orElseGet(() -> survey.middle(e.where())))));
            }
            return out;
        }
    }
}
