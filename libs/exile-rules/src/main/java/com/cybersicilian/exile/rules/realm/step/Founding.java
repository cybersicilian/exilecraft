package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Settling;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HamletFounded;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Step 12: a full, fed realm (people at 80% of its lands' capacity, fed 900‰ or better) sends settlers to the free site
 * on unheld land beside it that its people want most ({@link Settling}: the features it settles by, then its preferred
 * land kinds). A land of its own whose town was razed or ravaged is settled again a generation later, full realm or
 * not, under the barony it still holds (#1700); no one builds on a ruin within living memory, so it stays beside the
 * new hamlet. The founding is placed at the site's feature, so a ford town is founded at the ford, and leaves a hamlet
 * site there (and a mine when the feature is an ore body). A younger child of the house holds the new barony. At most
 * one per realm per season; never for a landless people.
 */
final class Founding {
    /** Seasons a ruined land lies empty before its survivors go back: a generation, 20 years. */
    static final int GENERATION = 80;
    /** Seasons a ruin is remembered, and left alone: 30 years, as long as the director's memory. */
    static final int MEMORY = 120;

    private Founding() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> taken = new HashSet<>();
        Set<HouseId> done = new HashSet<>();
        for (Holding realm : ix.tops()) {
            Optional<HouseId> h = ix.houseOf(realm);
            if (h.isEmpty() || !done.add(h.get()) || x.player(h.get())) continue;
            Culture cu = ix.cultureOf(h.get());
            if (!cu.landed()) continue;
            List<LandId> lands = ix.lands(realm);
            List<TownView> towns = lands.stream().flatMap(l -> ix.towns(l).stream()).toList();
            long pop = towns.stream().mapToLong(TownView::population).sum();
            long cap = lands.stream().mapToLong(l -> ix.geo.land(l).capacity()).sum();
            long fed = towns.isEmpty() ? 0 : towns.stream().mapToLong(TownView::fedPermille).sum() / towns.size();
            Optional<Settling.Site> site = home(x, cu, lands, taken);
            if (site.isEmpty() && (pop * 10 < cap * 8 || fed < 900)) continue;
            if (site.isEmpty()) site = site(x, cu, lands, taken);
            if (site.isEmpty()) continue;
            Land land = site.get().land();
            Optional<Holding> held = ix.barony(land.id());
            Optional<Person> founder = held.flatMap(Holding::holder).map(ix::person).filter(Person::alive)
                    .or(() -> Heirs.cadet(ix, h.get(), realm));
            if (founder.isEmpty()) continue;
            taken.add(land.id().v());
            boolean vassal = realm.rank() != Rank.BARONY;
            PersonId by = founder.get().id();
            Holding barony = held.map(b -> b.holder().equals(Optional.of(by)) ? b : b.withHolder(Optional.of(by), 50))
                    .orElseGet(() -> new Holding(new HoldingId(x.newId()), Rank.BARONY, List.of(land.id()),
                            vassal ? Optional.of(realm.id()) : Optional.empty(), Optional.of(by), cu.id(), 50, 0,
                            vassal ? Tithe.rateFor(ix, realm, cu) : 0, 100, false, 0));
            Land.SiteSlot slot = site.get().slot();
            SiteId sid = new SiteId(x.newId());
            HamletFounded hf = x.emit(new HamletFounded(x.head(35, land.id(), founder.get().id().v(), barony.id().v())
                    .at(slot.feature()).in(sid), land.id(), slot.index(), barony));
            Optional<HouseId> house = Optional.of(h.get());
            x.site(sid, new Site.Plan(Site.Kind.HAMLET, land.id(), Optional.of(slot.index()), slot.feature(), cu.id(),
                    house), hf.cause(), 0);
            if (site.get().feature().map(f -> f.is(Feature.Kind.ORE)).orElse(false)) {
                x.site(new SiteId(x.newId()), new Site.Plan(Site.Kind.MINE, land.id(), Optional.empty(), slot.feature(),
                        cu.id(), house), hf.cause(), 0);
            }
        }
    }

    private static Optional<Settling.Site> site(Ctx x, Culture cu, List<LandId> lands, Set<Integer> taken) {
        Index ix = x.ix;
        return Settling.best(cu, ix.geo.lands().stream()
                .filter(l -> !l.freeSites().isEmpty() && ix.barony(l.id()).isEmpty() && !taken.contains(l.id().v()))
                .filter(l -> lands.stream().anyMatch(m -> ix.geo.adjacent(m, l.id())))
                .toList(), (l, s) -> open(x, l, s));
    }

    /**
     * A land of the realm's own whose town is gone (razed or ravaged, #1700): a generation after it fell its survivors
     * go back, full realm or not, before the realm reaches for new land, under the barony it still holds: to the very
     * place it stood once no one living remembers the ruin, else to another free site.
     */
    private static Optional<Settling.Site> home(Ctx x, Culture cu, List<LandId> lands, Set<Integer> taken) {
        Index ix = x.ix;
        List<Land> own = lands.stream().filter(l -> ix.towns(l).isEmpty() && !taken.contains(l.v()))
                .filter(l -> ix.sites().on(l).stream().filter(s -> s.settlement() && s.fell().isPresent())
                        .allMatch(s -> x.turn - s.fell().get().by().turn() >= GENERATION))
                .map(ix.geo::land).toList();
        return Settling.best(cu, own, (l, s) -> open(x, l, s) && stood(ix, l, s).findAny().isPresent())
                .or(() -> Settling.best(cu, own, (l, s) -> open(x, l, s)));
    }

    /**
     * Settlers build on no ruin within living memory, so a fresh one stays a place to find (#1700), and on no ruin a
     * beast dens in; a ruin everyone has forgotten is a site like any other.
     */
    private static boolean open(Ctx x, Land l, Land.SiteSlot s) {
        return stood(x.ix, l, s).allMatch(k -> k.fell().filter(f -> x.turn - f.by().turn() > MEMORY).isPresent())
                && x.ix.s.beasts().stream().filter(Beast::alive).map(b -> x.ix.sites().get(b.lair()))
                .noneMatch(k -> k.land().equals(l.id()) && k.slot().equals(Optional.of(s.index())));
    }

    /** The settlements that ever stood at this site. */
    private static Stream<Site> stood(Index ix, Land l, Land.SiteSlot s) {
        return ix.sites().on(l.id()).stream().filter(k -> k.settlement() && k.slot().equals(Optional.of(s.index())));
    }
}
