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
import com.cybersicilian.exile.rules.world.FeederTree;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Step 14: the places a season of trade and exile leaves (docs/lore-generation.md rule 2). Two settlements on
 * neighbouring lands whose towns trade (a tie of {@link #ROAD_TIE} or more) are joined by a road over the crossing
 * between them, a bridge where that crossing is one; a sea lane makes none. A realm's settlements are joined too, by
 * roads that feed the seat above them (#1949, as in play: Ian, 2026-12-03, "Settlements in the same realm should be
 * generally connected to each other, feeding in to the capital of the parent"): a barony's lands to its seat, the
 * baronies' seats to their liege's, by the {@link FeederTree} over hops on land, with a road at every crossing on the
 * way. A house driven from every land, which built a town, camps beside the last town it built; the camp is struck
 * when it holds land again or dies out.
 */
final class Places {
    /** The tie at which two towns' trade wears a road: kin realms settle at 50, allies at 45. */
    static final int ROAD_TIE = 45;

    private Places() {
    }

    static void run(Ctx x) {
        roads(x);
        realmRoads(x);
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

    /**
     * Each independent realm's roads, realms in id order: along every feed of its tree, a road over each crossing on
     * the way over land, unless one is there. Lands only the sea joins get none (a sea lane makes no road).
     */
    private static void realmRoads(Ctx x) {
        Index ix = x.ix;
        Set<LandId> placed = new HashSet<>();
        for (Holding top : ix.tops()) {
            Optional<Realm> realm = realm(x, top, placed);
            if (realm.isEmpty()) continue;
            for (FeederTree.Feed<LandId> f : FeederTree.feeds(realm.get().group(), ix.geo::roadHops)) {
                List<LandId> way = ix.geo.way(f.from(), f.to());
                for (int i = 0; i + 1 < way.size(); i++) {
                    LandId lo = way.get(i).compareTo(way.get(i + 1)) < 0 ? way.get(i) : way.get(i + 1);
                    LandId hi = lo.equals(way.get(i)) ? way.get(i + 1) : way.get(i);
                    // A survey can leave a link one way only, and the way may have walked it from the higher land.
                    Optional<Land.Link> either = ix.geo.land(lo).link(hi).or(() -> ix.geo.land(hi).link(lo));
                    if (either.isEmpty()) continue;
                    Land.Link link = either.get();
                    Site.Plan road = new Site.Plan(link.crossing() == Land.Crossing.BRIDGE ? Site.Kind.BRIDGE
                            : Site.Kind.ROAD, lo, Optional.of(hi), Optional.empty(), link.feature(),
                            ix.barony(lo).map(Holding::culture).orElse(top.culture()), Optional.empty());
                    if (x.find(road).isEmpty()) x.deed(road, 10, top.id().v());
                }
            }
        }
    }

    /** A holding's settled lands as a group under its capital land, with the people of that land. */
    private record Realm(FeederTree.Group<LandId> group, int people) {
    }

    /**
     * A holding's group: its own lands with a standing settlement (each land once, in id order) and its vassals' groups
     * (in id order), under the seat when a settlement stands there, else the capital of the vassal holding the seat,
     * else its most-peopled land or vassal capital (the lower land between equals). Empty when it has no settlement.
     */
    private static Optional<Realm> realm(Ctx x, Holding h, Set<LandId> placed) {
        Index ix = x.ix;
        List<LandId> own = new ArrayList<>();
        for (LandId l : h.lands().stream().sorted().toList()) {
            if (town(x, l).isPresent() && placed.add(l)) own.add(l);
        }
        List<Holding> vassals = ix.vassals(h).stream().sorted(Comparator.comparing(Holding::id)).toList();
        List<Realm> parts = new ArrayList<>();
        List<Holding> partOf = new ArrayList<>();
        for (Holding v : vassals) {
            Optional<Realm> r = realm(x, v, placed);
            if (r.isPresent()) {
                parts.add(r.get());
                partOf.add(v);
            }
        }
        if (own.isEmpty() && parts.isEmpty()) return Optional.empty();
        LandId seat = ix.seat(h);
        LandId capital = null;
        int people = -1;
        if (own.contains(seat)) {
            capital = seat;
            people = people(ix, seat);
        } else {
            for (int i = 0; i < parts.size() && capital == null; i++) {
                if (ix.lands(partOf.get(i)).contains(seat)) {
                    capital = parts.get(i).group().capital();
                    people = parts.get(i).people();
                }
            }
        }
        if (capital == null) {
            for (LandId l : own) {
                int p = people(ix, l);
                if (p > people || (p == people && l.compareTo(capital) < 0)) {
                    capital = l;
                    people = p;
                }
            }
            for (Realm r : parts) {
                LandId l = r.group().capital();
                if (r.people() > people || (r.people() == people && l.compareTo(capital) < 0)) {
                    capital = l;
                    people = r.people();
                }
            }
        }
        List<FeederTree.Group<LandId>> groups = parts.stream().map(Realm::group).toList();
        return Optional.of(new Realm(new FeederTree.Group<>(capital, own, groups), people));
    }

    private static int people(Index ix, LandId land) {
        return ix.towns(land).stream().mapToInt(TownView::population).sum();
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
