package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Site;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/** Conservative ledger-backed candidates for a newcomer's origin and an event at that origin. */
public final class Past {
    private Past() {}

    /** Both citations resolve in the ledger; the origin existed at birth and the event happened during life. */
    public record Facts(SiteId origin, long originEvent, long experienceEvent) {}

    /** A nearby settlement of the person's people, with an event at that precise site during their lifetime. */
    public static Optional<Facts> pick(StoryWorld world, LandId home, CultureId people, int ageYears, Random random) {
        if (ageYears < 0 || world.land(home).isEmpty()) return Optional.empty();
        long birth = (long) world.turn() - (long) ageYears * StoryWorld.TURNS_A_YEAR;
        List<LandId> nearby = new java.util.ArrayList<>(world.land(home).orElseThrow().neighbours());
        nearby.add(home);
        List<Facts> candidates = world.s.sites().stream()
                .filter(Site::settlement)
                .filter(s -> nearby.contains(s.land()) && s.builder().equals(people))
                .filter(s -> s.made().turn() <= birth && s.fell().map(f -> f.by().turn() >= birth).orElse(true))
                .filter(s -> world.event(s.made().eventId()).isPresent())
                .flatMap(s -> world.history().stream()
                        .filter(e -> e.turn() >= birth && e.turn() <= world.turn())
                        .filter(e -> e.turn() <= s.fell().map(f -> f.by().turn()).orElse(world.turn()))
                        .filter(e -> atSite(e, s))
                        .filter(Past::experience)
                        .map(e -> new Facts(s.id(), s.made().eventId(), e.id())))
                .toList();
        return candidates.isEmpty() ? Optional.empty() : Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    private static boolean atSite(RealmEvent e, Site site) {
        // Some SiteFell events name their site in the payload without setting Head.site.
        return e.head().site().filter(site.id()::equals).isPresent()
                || e instanceof RealmEvent.SiteFell fall && fall.site().equals(site.id());
    }

    private static boolean experience(RealmEvent e) {
        return e instanceof RealmEvent.SiegeSettled || e instanceof RealmEvent.BeastRaided
                || e instanceof RealmEvent.SiteFell || e instanceof RealmEvent.Married;
    }
}
