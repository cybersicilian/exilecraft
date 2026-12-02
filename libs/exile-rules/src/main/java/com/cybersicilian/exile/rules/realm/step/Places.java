package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Step 13: the places a season of trade and exile leaves (docs/lore-generation.md rule 2). Two settlements on
 * neighbouring lands whose towns trade (a tie of {@link #ROAD_TIE} or more) are joined by a road over the crossing
 * between them, a bridge where that crossing is one; a sea lane makes none. A house driven from every land, which
 * built a town, camps beside the last town it built; the camp is struck when it holds land again or dies out.
 */
final class Places {
    /** The tie at which two towns' trade wears a road: kin realms settle at 50, allies at 45. */
    static final int ROAD_TIE = 45;

    private Places() {
    }

    static void run(Ctx x) {
        roads(x);
        camps(x);
    }

    private static void roads(Ctx x) {
        Index ix = x.ix;
        Map<Integer, TownView> towns = new HashMap<>();
        for (TownView t : ix.w.towns()) towns.put(t.id().v(), t);
        List<TieView> ties = ix.w.ties().stream().filter(t -> t.standing() >= ROAD_TIE)
                .sorted(Comparator.comparing((TieView t) -> t.a()).thenComparing(TieView::b)).toList();
        for (TieView t : ties) {
            TownView a = towns.get(t.a().v());
            TownView b = towns.get(t.b().v());
            if (a == null || b == null || a.land().equals(b.land())) continue;
            LandId lo = a.land().compareTo(b.land()) < 0 ? a.land() : b.land();
            LandId hi = lo.equals(a.land()) ? b.land() : a.land();
            Optional<Site> from = town(x, lo);
            Optional<Land.Link> link = ix.geo.land(lo).link(hi);
            if (from.isEmpty() || town(x, hi).isEmpty() || link.isEmpty()) continue;
            Land.Crossing c = link.get().crossing();
            if (c == Land.Crossing.SEA) continue;
            Site.Plan road = new Site.Plan(c == Land.Crossing.BRIDGE ? Site.Kind.BRIDGE : Site.Kind.ROAD, lo,
                    Optional.of(hi), Optional.empty(), link.get().feature(),
                    ix.barony(lo).map(Holding::culture).orElse(from.get().builder()), Optional.empty());
            if (x.find(road).isEmpty()) x.deed(road, 10, a.id().v(), b.id().v());
        }
    }

    private static Optional<Site> town(Ctx x, LandId land) {
        return x.dwelling(land).filter(s -> s.settlement() && s.standing());
    }

    private static void camps(Ctx x) {
        Index ix = x.ix;
        for (House h : ix.s.houses()) {
            Optional<Site> camp = ix.sites().of(h.id(), Site.Kind.CAMP);
            boolean exiled = h.living() && ix.cultureOf(h.id()).landed() && ix.realm(h.id()).isEmpty()
                    && !ix.members(h.id()).isEmpty();
            if (camp.isPresent() && !exiled) {
                x.emit(new SiteFell(x.head(5, camp.get().land(), h.id().v()).at(camp.get()), camp.get().id(),
                        Site.How.ABANDONED));
            } else if (camp.isEmpty() && exiled) {
                List<Site> built = ix.sites().builtBy(h.id()).stream().filter(Site::settlement).toList();
                if (built.isEmpty()) continue;
                LandId land = built.get(built.size() - 1).land();
                x.deed(new Site.Plan(Site.Kind.CAMP, land, Optional.empty(), Optional.empty(), h.culture(),
                        Optional.of(h.id())), 15, h.id().v());
            }
        }
    }
}
