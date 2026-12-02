package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Settling;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HamletFounded;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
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

/**
 * Step 11: a full, fed realm (people at 80% of its lands' capacity, fed 900‰ or better) sends settlers to the free site
 * on unheld land beside it that its people want most ({@link Settling}: the features it settles by, then its preferred
 * land kinds). The founding is placed at the site's feature, so a ford town is founded at the ford, and leaves a
 * hamlet site there (and a mine when the feature is an ore body). A younger child of the house holds the new barony.
 * At most one per realm per season; never for a landless people.
 */
final class Founding {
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
            if (pop * 10 < cap * 8 || fed < 900) continue;
            Optional<Settling.Site> site = site(ix, cu, lands, taken);
            Optional<Person> founder = Heirs.cadet(ix, h.get(), realm);
            if (site.isEmpty() || founder.isEmpty()) continue;
            Land land = site.get().land();
            taken.add(land.id().v());
            boolean vassal = realm.rank() != Rank.BARONY;
            Holding barony = new Holding(new HoldingId(x.newId()), Rank.BARONY, List.of(land.id()),
                    vassal ? Optional.of(realm.id()) : Optional.empty(), Optional.of(founder.get().id()), cu.id(), 50,
                    0, vassal ? Tithe.rateFor(ix, realm, cu) : 0, 100, false, 0);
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

    private static Optional<Settling.Site> site(Index ix, Culture cu, List<LandId> lands, Set<Integer> taken) {
        return Settling.best(cu, ix.geo.lands().stream()
                .filter(l -> !l.freeSites().isEmpty() && ix.barony(l.id()).isEmpty() && !taken.contains(l.id().v()))
                .filter(l -> lands.stream().anyMatch(m -> ix.geo.adjacent(m, l.id())))
                .toList());
    }
}
