package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Grounds;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 13: heirlooms are commissioned and lost. A wealthy ruler (seat treasury at least {@code commissionTreasury})
 * may mark an occasion this season: a CROWN for a coronation (a duchy or kingdom raised, taken or inherited), a BLADE
 * or BANNER for a victory (a BLADE for a beast's slayer), a RING for a great wedding, a RELIC for a founding; at most {@code artifactsPerYear}, the
 * most salient first, each on a {@code commissionPermille} roll. The material is one of the maker's people's tags.
 * Heirlooms leave the world too: a sacked house may have one carried off (or lost in the burning), and once a year
 * each kept heirloom risks a mishap ({@code lossPermille}). Surrender in peace and a house's end are told elsewhere.
 */
final class Making {
    private Making() {
    }

    private record Candidate(Artifact.Form form, Occasion occasion, Person maker, int salience, Cause cause,
                             Head at) {
    }

    static void run(Ctx x) {
        Set<Integer> moved = new HashSet<>();
        plunder(x, moved);
        mishaps(x, moved);
        commission(x);
    }

    private static void commission(Ctx x) {
        Index ix = x.ix;
        int year = Math.floorDiv(x.turn, 4);
        long made = ix.s.artifacts().stream()
                .filter(a -> !a.life().isEmpty() && Math.floorDiv(a.life().get(0).turn(), 4) == year).count();
        long budget = x.t.artifactsPerYear() - made;
        if (budget <= 0) return;
        List<Candidate> cs = new ArrayList<>();
        for (RealmEvent e : x.prior) {
            switch (e) {
                case Usurped u when u.title().rank() != Rank.BARONY -> u.title().holder().map(ix::person)
                        .ifPresent(p -> cs.add(new Candidate(Artifact.Form.CROWN, Occasion.CORONATION, p, 70,
                                e.cause(), e.head())));
                case Elevated el when el.created().isPresent() -> el.created().get().holder().map(ix::person)
                        .ifPresent(p -> cs.add(new Candidate(Artifact.Form.CROWN, Occasion.CORONATION, p, 65,
                                e.cause(), e.head())));
                case HeirSucceeded h when h.houseHead() && rank(ix, h) == Rank.KINGDOM -> cs.add(new Candidate(
                        Artifact.Form.CROWN, Occasion.CORONATION, ix.person(h.heir()), 60, e.cause(), e.head()));
                case PeaceMade pm when pm.winner() != Side.NONE -> {
                    HouseId w = pm.winner() == Side.ATTACKER ? house(e, 0) : house(e, 1);
                    Artifact.Form f = pm.winner() == Side.ATTACKER ? Artifact.Form.BLADE : Artifact.Form.BANNER;
                    ix.ruler(w).ifPresent(p -> cs.add(new Candidate(f, Occasion.VICTORY, p, 50, e.cause(),
                            e.head())));
                }
                case BeastSlain b -> cs.add(new Candidate(Artifact.Form.BLADE, Occasion.VICTORY, ix.person(b.hero()),
                        55, e.cause(), e.head()));
                case Married m when Matchmaking.rank(ix, ix.person(m.a())) >= 2 -> cs.add(new Candidate(
                        Artifact.Form.RING, Occasion.WEDDING, ix.person(m.a()), 30, e.cause(), e.head()));
                case HamletFounded f -> ix.houseOf(ix.top(ix.barony(f.land()).orElse(f.barony())))
                        .flatMap(ix::ruler).ifPresent(p -> cs.add(new Candidate(Artifact.Form.RELIC,
                                Occasion.FOUNDING, p, 35, e.cause(), e.head())));
                default -> { }
            }
        }
        cs.sort(Comparator.comparingInt((Candidate c) -> -c.salience()).thenComparingLong(c -> c.cause().eventId())
                .thenComparing(c -> c.maker().id()));
        Set<HouseId> marked = new HashSet<>();
        for (Candidate c : cs) {
            if (budget <= 0) break;
            HouseId h = c.maker().house();
            if (!c.maker().alive() || !wealthy(x, h) || !marked.add(h)) continue;
            if (x.roll(c.cause().eventId(), 12) * 1000 >= x.t.commissionPermille()) continue;
            budget--;
            Culture cu = ix.cultureOf(h);
            String tag = cu.materials().isEmpty() ? "#c:ingots/iron"
                    : cu.materials().get(x.pick(c.maker().id().v(), c.form().ordinal(), cu.materials().size()));
            ArtifactId id = new ArtifactId(x.newId());
            LandId where = c.at().where();
            Head head = x.head(c.salience() + 10, where, List.of(c.cause()), c.maker().id().v(), id.v());
            if (head.site().isEmpty()) head = head.like(c.at()); // a beast slain where nobody lives
            if (c.form() == Artifact.Form.RELIC) head = shrine(x, cu, h, where, head);
            Artifact a = new Artifact(id, c.form(), tag, c.maker().id(), Optional.of(h), Optional.empty(), Optional.empty(),
                    List.of(new Cause(head.id(), x.turn)));
            x.emit(new ArtifactMade(head, a, c.occasion()));
        }
    }

    /** A relic is kept at its people's shrine: at the feature they want most on the land it was made for. */
    private static Head shrine(Ctx x, Culture cu, HouseId h, LandId land, Head head) {
        if (land.equals(LandId.NONE)) return head;
        return Grounds.holiest(cu, List.of(x.ix.geo.land(land))).map(sp -> x.place(new Site.Plan(Site.Kind.SHRINE,
                land, Optional.empty(), Optional.of(sp.feature()), cu.id(), Optional.of(h)), head)).orElse(head);
    }

    private static boolean wealthy(Ctx x, HouseId h) {
        return x.ix.realm(h).flatMap(x.ix::seatTown).map(t -> t.treasuryCopper() >= x.t.commissionTreasury())
                .orElse(false);
    }

    /** A sacked or razed house may lose its first heirloom: carried off by the sacker, or lost in the burning. */
    private static void plunder(Ctx x, Set<Integer> moved) {
        Index ix = x.ix;
        for (RealmEvent e : x.prior) {
            if (!(e instanceof SiegeSettled s) || (s.outcome() != Outcome.SACKED && s.outcome() != Outcome.RAZED)) {
                continue;
            }
            HouseId sacker = house(e, 0);
            HouseId sacked = house(e, 1);
            Optional<Artifact> a = ix.s.artifacts().stream()
                    .filter(r -> r.holder().equals(Optional.of(sacked)) && !moved.contains(r.id().v())).findFirst();
            if (a.isEmpty() || x.roll(s.id(), 13) * 1000 >= x.t.plunderPermille()) continue;
            moved.add(a.get().id().v());
            boolean kept = x.roll(s.id(), 14) < 0.5 && ix.house(sacker).living();
            x.emit(new ArtifactMoved(x.head(40, e.where(), List.of(e.cause()), a.get().id().v(), sacker.v()).like(e.head()),
                    a.get().id(), kept ? Optional.of(sacker) : Optional.empty(),
                    kept ? Optional.empty() : Optional.of(e.where()), Loss.PLUNDERED));
        }
    }

    /** Once a year, in winter, each kept heirloom risks fire, flood or a wreck, and is lost near its house's seat. */
    private static void mishaps(Ctx x, Set<Integer> moved) {
        if (Math.floorMod(x.turn, 4) != 3) return;
        Index ix = x.ix;
        for (Artifact a : ix.s.artifacts()) {
            if (a.holder().isEmpty() || moved.contains(a.id().v())) continue;
            if (x.roll(a.id().v(), 15) * 1000 >= x.t.lossPermille()) continue;
            LandId home = Vitals.home(ix, a.holder().get());
            moved.add(a.id().v());
            x.emit(new ArtifactMoved(x.head(35, home, a.id().v(), a.holder().get().v()), a.id(), Optional.empty(),
                    home.equals(LandId.NONE) ? Optional.empty() : Optional.of(home), Loss.MISHAP));
        }
    }

    private static Rank rank(Index ix, HeirSucceeded h) {
        Holding held = ix.holding(h.holding());
        return held == null ? Rank.BARONY : held.rank();
    }

    private static HouseId house(RealmEvent e, int i) {
        return new HouseId((int) (long) e.figures().get(i));
    }
}
