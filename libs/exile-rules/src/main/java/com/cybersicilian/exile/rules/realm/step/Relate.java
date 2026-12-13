package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Diplomacy;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Relations;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Drifted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeFaded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HeatDrift;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactBroken;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.Gift;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Step 4: realms that stand well together and share a marriage or an enemy ally; alliances that sour break, and the
 * betrayed side swears a grudge. Grudges cool by their people's decay, never below 10 while the wronged lives.
 *
 * <p>Then the rest of diplomacy (docs/plans/realm-politics-deepening.md phases 4 to 6). Bordering realms at good
 * standing treat for open roads, and a pact gone sour is broken off (#1916). A realm three times a neighbour's power
 * may ask it for tribute: paid, the stronger protects the weaker; refused or stopped, the stronger holds a claim on
 * it (#1917). Gifts, players' and the realms' own, leave goodwill for two years (#1918). A player house is never
 * asked for tribute and sends no gift of the realm's choosing; it treats by its TREAT order and gives by its deeds.
 */
final class Relate {
    private Relate() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Relations rel = x.rel();
        List<HouseId> realms = new ArrayList<>(new TreeSet<>(ix.tops().stream()
                .map(ix::houseOf).flatMap(Optional::stream).toList()));
        for (int i = 0; i < realms.size(); i++) {
            for (int j = i + 1; j < realms.size(); j++) {
                HouseId a = realms.get(i), b = realms.get(j);
                pair(x, rel, a, b);
                treat(x, rel, a, b);
                if (!tribute(x, rel, a, b)) send(x, rel, a, b);
            }
        }
        given(x, rel);
        List<HeatDrift> heats = new ArrayList<>();
        for (Grudge g : ix.s.grudges()) {
            int heat = g.heat() - ix.cultureOf(g.holder()).grudgeDecay();
            boolean wrongedLives = g.wronged().map(ix::person).map(Person::alive).orElse(false);
            if (wrongedLives) heat = Math.max(10, heat);
            if (heat <= 0 || !ix.house(g.holder()).living()) {
                x.emit(new GrudgeFaded(x.head(5, LandId.NONE, List.of(g.cause()), g.holder().v(), g.against().v()),
                        g.id()));
            } else if (heat != g.heat()) {
                heats.add(new HeatDrift(g.id(), Math.min(100, heat)));
            }
        }
        if (!heats.isEmpty()) x.emit(new Drifted(x.head(0, LandId.NONE), List.of(), heats, List.of()));
    }

    private static void pair(Ctx x, Relations rel, HouseId a, HouseId b) {
        Index ix = x.ix;
        int r = rel.tie(a, b);
        Optional<Pact> alliance = rel.pact(a, b, Pact.Kind.ALLIANCE);
        LandId where = Vitals.home(ix, a);
        if (alliance.isPresent() && r < 20) {
            long pa = ix.realm(a).map(ix::power).orElse(0L);
            long pb = ix.realm(b).map(ix::power).orElse(0L);
            HouseId breaker = pa > pb || (pa == pb && a.compareTo(b) < 0) ? a : b;
            HouseId other = breaker.equals(a) ? b : a;
            PactBroken pb2 = x.emit(new PactBroken(x.head(40, where, breaker.v(), other.v()), breaker, other,
                    Pact.Kind.ALLIANCE));
            x.grudge(other, breaker, Grudge.Tag.BETRAYED, 70, ix.ruler(other).map(Person::id), pb2.cause(), where);
        } else if (alliance.isEmpty() && r >= 60 && !rel.atWar(a, b)) {
            boolean married = married(ix, a, b);
            if (married || rel.sharedEnemy(a, b)) {
                Pact p = new Pact(a, b, Pact.Kind.ALLIANCE, x.turn + x.t.allianceTurns(), married);
                x.emit(new PactMade(x.head(25, where, a.v(), b.v()), p));
            }
        }
    }

    /** The stronger of two realms, the lower id on a tie: the one that breaks a pact off. */
    private static HouseId stronger(Index ix, HouseId a, HouseId b) {
        long pa = ix.realm(a).map(ix::power).orElse(0L);
        long pb = ix.realm(b).map(ix::power).orElse(0L);
        return pa > pb || (pa == pb && a.compareTo(b) < 0) ? a : b;
    }

    /** Whether the player house {@code h} asks {@code other}'s realm for a trade pact this season. */
    private static boolean asks(Ctx x, HouseId h, HouseId other) {
        return x.player(h) && x.order(h, PlayerOrder.Kind.TREAT)
                .filter(o -> x.ix.realm(other).map(t -> t.id().v() == o.target()).orElse(false)).isPresent();
    }

    /**
     * Trade pacts (#1916): two bordering realms at peace open their roads to each other at standing
     * {@link Diplomacy#TRADE_AT}; a player house is never bound without asking, and its TREAT order is taken at
     * {@link Diplomacy#TRADE_ASKED_AT}. A pact whose realms fall below {@link Diplomacy#TRADE_BREAK} is broken off
     * by the stronger, without a grudge: roads shut, nobody was betrayed. War breaks them where it is declared.
     */
    private static void treat(Ctx x, Relations rel, HouseId a, HouseId b) {
        Index ix = x.ix;
        int r = rel.tie(a, b);
        LandId where = Vitals.home(ix, a);
        if (rel.pact(a, b, Pact.Kind.TRADE).isPresent()) {
            if (r >= Diplomacy.TRADE_BREAK || rel.atWar(a, b)) return;
            HouseId breaker = stronger(ix, a, b);
            HouseId other = breaker.equals(a) ? b : a;
            x.emit(new PactBroken(x.head(15, where, breaker.v(), other.v()), breaker, other, Pact.Kind.TRADE));
            return;
        }
        if (rel.atWar(a, b) || rel.embargoed(a, b) || !rel.borders(a, b)) return;
        boolean players = x.player(a) || x.player(b);
        boolean agreed = players ? (asks(x, a, b) || asks(x, b, a)) && r >= Diplomacy.TRADE_ASKED_AT
                : r >= Diplomacy.TRADE_AT;
        if (!agreed) return;
        Pact p = new Pact(a, b, Pact.Kind.TRADE, x.turn + Diplomacy.TRADE_TURNS, false);
        x.emit(new PactMade(x.head(15, where, a.v(), b.v()), p));
    }

    /**
     * Tribute (#1917), and whether the two are bound by one. A tributary that falls out with its protector
     * (standing under {@link Diplomacy#TRIBUTE_BREAK}) or outgrows it stops paying, and the protector holds a claim
     * on its realm for it: a reason for war. Between two free realms of different peoples (one people's baronies
     * swear fealty instead), bordering and at peace, the one {@link Diplomacy#TRIBUTE_POWER} times the other's power
     * may ask: the weaker pays at standing {@link Diplomacy#TRIBUTE_ACCEPT_AT} or better and is protected, else it
     * refuses and the stronger holds the claim.
     */
    private static boolean tribute(Ctx x, Relations rel, HouseId a, HouseId b) {
        Index ix = x.ix;
        Optional<Pact> held = rel.pact(a, b, Pact.Kind.TRIBUTE);
        if (held.isPresent()) {
            HouseId payer = held.get().payer().get();
            HouseId protector = held.get().protector().get();
            Optional<Holding> paying = ix.realm(payer);
            Optional<Holding> guarding = ix.realm(protector);
            LandId where = Vitals.home(ix, payer);
            if (paying.isEmpty() || guarding.isEmpty()) {   // one of them holds no land now: nothing to pay or guard
                x.emit(new PactBroken(x.head(5, where, payer.v(), protector.v()), payer, protector, Pact.Kind.TRIBUTE));
                return false;
            }
            if (rel.tie(a, b) >= Diplomacy.TRIBUTE_BREAK
                    && !Diplomacy.outgrown(ix.power(paying.get()), ix.power(guarding.get()))) return true;
            PactBroken broke = x.emit(new PactBroken(x.head(35, where, payer.v(), protector.v()), payer, protector,
                    Pact.Kind.TRIBUTE));
            x.claim(protector, paying.get().id(), Claim.Kind.TRIBUTE, 1, broke.cause());
            return false;
        }
        if (x.player(a) || x.player(b) || !rel.borders(a, b) || rel.atWar(a, b) || rel.allied(a, b)) return false;
        if (ix.cultureOf(a).id().equals(ix.cultureOf(b).id())) return false;
        Optional<Holding> ra = ix.realm(a);
        Optional<Holding> rb = ix.realm(b);
        if (ra.isEmpty() || rb.isEmpty()) return false;
        long pa = ix.power(ra.get());
        long pb = ix.power(rb.get());
        boolean aStrong = pa >= pb * Diplomacy.TRIBUTE_POWER;
        if (!aStrong && pb < pa * Diplomacy.TRIBUTE_POWER) return false;
        HouseId strong = aStrong ? a : b;
        HouseId weak = aStrong ? b : a;
        Holding weakRealm = (aStrong ? rb : ra).get();
        if (ix.power(weakRealm) <= 0 || rel.tributeOf(weak).isPresent() || rel.tributeOf(strong).isPresent()) return false;
        if (x.roll(weak.v(), 1) >= Diplomacy.TRIBUTE_ASK_PERMILLE / 1000.0) return false;
        LandId where = Vitals.home(ix, weak);
        if (rel.tie(a, b) >= Diplomacy.TRIBUTE_ACCEPT_AT) {
            x.emit(new PactMade(x.head(30, where, weak.v(), strong.v()),
                    Pact.tribute(weak, strong, x.turn + Diplomacy.TRIBUTE_TURNS)));
            return true;
        }
        boolean claimed = ix.s.claims().stream().anyMatch(c -> c.house().equals(strong)
                && c.on().equals(weakRealm.id()) && c.kind() == Claim.Kind.TRIBUTE);
        if (!claimed) x.claim(strong, weakRealm.id(), Claim.Kind.TRIBUTE, 1, null);
        return false;
    }

    /**
     * A realm's own gift (#1918): on cool terms with a bordering realm at least as strong, a ruler who is not GREEDY
     * may send a share of the seat's purse to mend them. The coin moves seat to seat, and goodwill follows.
     */
    private static void send(Ctx x, Relations rel, HouseId a, HouseId b) {
        Index ix = x.ix;
        if (x.player(a) || x.player(b) || !rel.borders(a, b) || rel.atWar(a, b)) return;
        if (rel.pact(a, b, Pact.Kind.GOODWILL).isPresent()) return;
        int r = rel.tie(a, b);
        if (r >= Diplomacy.GIFT_BELOW || r < Diplomacy.GIFT_ABOVE) return;
        HouseId to = stronger(ix, a, b);
        HouseId from = to.equals(a) ? b : a;
        if (ix.ruler(from).map(p -> p.has(TraitTag.GREEDY)).orElse(true)) return;
        if (x.roll(from.v(), 2) >= Diplomacy.GIFT_SEND_PERMILLE / 1000.0) return;
        Optional<Holding> giving = ix.realm(from);
        Optional<Holding> taking = ix.realm(to);
        if (giving.isEmpty() || taking.isEmpty()) return;
        Optional<TownView> purse = ix.seatTown(giving.get());
        Optional<TownView> seat = ix.seatTown(taking.get());
        if (purse.isEmpty() || seat.isEmpty() || purse.get().id().equals(seat.get().id())) return;
        long copper = x.purse(purse.get()) * Diplomacy.GIFT_PURSE / 1000;
        if (!Diplomacy.noticed(copper, seat.get().incomeCopper())) return;
        TitheMoved sent = x.emit(new TitheMoved(x.head(0, purse.get().land(), giving.get().id().v(), taking.get().id().v()),
                giving.get().id(), taking.get().id(), purse.get().id(), seat.get().id(), copper));
        Pact p = new Pact(from, to, Pact.Kind.GOODWILL, x.turn + Diplomacy.GOODWILL_TURNS, false);
        x.emit(new PactMade(x.head(15, seat.get().land(), List.of(sent.cause()), from.v(), to.v()), p));
    }

    /**
     * The gifts given in the world since the last turn (#1918, {@link Gift}): each pair of houses whose gifts together
     * are noticed by the receiving seat is on better terms for {@link Diplomacy#GOODWILL_TURNS} seasons; a gift given
     * while goodwill lasts renews it. The coin moved in the game already. A gift of less than nothing is one that was
     * sent and never came, its envoy robbed on the road: it counts for nothing, and when nothing the seat notices came
     * beside it, the seat takes back the goodwill that stood between the two.
     */
    private static void given(Ctx x, Relations rel) {
        Index ix = x.ix;
        List<Gift> gifts = ix.w.gifts();
        for (int i = 0; i < gifts.size(); i++) {
            Gift g = gifts.get(i);
            if (i > 0 && gifts.get(i - 1).from().equals(g.from()) && gifts.get(i - 1).to().equals(g.to())) continue;
            if (g.from().equals(g.to()) || ix.house(g.from()) == null || ix.house(g.to()) == null) continue;
            if (!ix.house(g.from()).living() || !ix.house(g.to()).living() || rel.atWar(g.from(), g.to())) continue;
            long copper = 0;
            boolean lost = false;
            for (Gift o : gifts) {
                if (!o.from().equals(g.from()) || !o.to().equals(g.to())) continue;
                copper += Math.max(0, o.copper());
                lost |= o.copper() < 0;
            }
            Optional<TownView> seat = ix.realm(g.to()).flatMap(ix::seatTown);
            if (seat.isEmpty()) continue;
            if (!Diplomacy.noticed(copper, seat.get().incomeCopper())) {
                // The gift never came (its envoy was robbed), and nothing else did: the seat takes its goodwill back.
                if (lost && rel.pact(g.from(), g.to(), Pact.Kind.GOODWILL).isPresent()) {
                    x.emit(new PactBroken(x.head(15, seat.get().land(), g.to().v(), g.from().v()), g.to(), g.from(),
                            Pact.Kind.GOODWILL));
                }
                continue;
            }
            Pact p = new Pact(g.from(), g.to(), Pact.Kind.GOODWILL, x.turn + Diplomacy.GOODWILL_TURNS, false);
            x.emit(new PactMade(x.head(15, seat.get().land(), g.from().v(), g.to().v()), p));
        }
    }

    /** Whether a living couple joins the two houses. */
    static boolean married(Index ix, HouseId a, HouseId b) {
        for (Person p : ix.members(a)) {
            Person s = p.spouse().map(ix::person).orElse(null);
            if (s != null && s.alive() && s.house().equals(b)) return true;
        }
        return false;
    }
}
