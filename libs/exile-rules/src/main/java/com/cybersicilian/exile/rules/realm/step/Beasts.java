package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.BeastId;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Shock;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 10: beasts (docs/lore-generation.md, "Beasts and their lairs"). The land leads: a beast of the config's roster
 * wakes only at a den its kind takes, a feature (a cave, a crater, volcanic ground) no standing site but a crypt holds
 * and no lair ever did, or a ruin on a land no settlement stands on, on a {@code wakePermille} roll a season, and a
 * Starfall that strikes a crater wakes a beast that dens there at once; at most one awake per {@link #LANDS_PER_BEAST} lands. Its
 * waking makes its lair, and the people of that land name it. A beast falls on the nearest town in its
 * {@code reach} on a {@code raidPermille} roll: {@link #RAID_DEAD}% of its people die, a hamlet left too few to stand is
 * ravaged to a ruin, a member of the house that held it may fall, and that house is wronged. Each season a wronged
 * house may send a hero ({@link #HUNT_PERMILLE}), its boldest untitled adult, to the lair: the hero wins at
 * p = valour / (valour + might) and is named for the kill, or dies there. A beast never slain lives on at its lair.
 * Towns near players and players' own are never raided (their raids are fought on-screen, not here).
 */
final class Beasts {
    /** Chance a season that a wronged house sends a hero, permille. */
    static final int HUNT_PERMILLE = 120;
    /** Share of a raided town's people killed, percent. */
    static final int RAID_DEAD = 10;
    /** Chance a raid kills a named member of the house that held the town, permille. */
    static final int KIN_PERMILLE = 250;
    /** Lands per beast awake at once. */
    static final int LANDS_PER_BEAST = 12;
    private static final int SALT = 0xBEA57;

    private Beasts() {
    }

    /** A place a beast may den: a land's feature, or a ruin (its slot, and its feature if it stood on one). */
    record Den(LandId land, Optional<Integer> slot, Optional<Integer> feature) {
    }

    static void run(Ctx x) {
        if (x.c.beasts().isEmpty()) return;
        Set<Integer> fallen = new HashSet<>();
        Set<Integer> slain = new HashSet<>();
        hunt(x, fallen, slain);
        raid(x, fallen, slain);
        wake(x, slain.size());
    }

    // --- the hunt ---

    private static void hunt(Ctx x, Set<Integer> fallen, Set<Integer> slain) {
        Index ix = x.ix;
        for (Beast b : ix.s.beasts()) {
            if (!b.alive()) continue;
            for (HouseId h : b.wronged()) {
                if (!ix.house(h).living() || x.roll(b.id().v() * 31L + h.v(), 5) * 1000 >= HUNT_PERMILLE) continue;
                Optional<Person> hero = hero(ix, h, fallen);
                if (hero.isEmpty()) continue;
                fight(x, b, hero.get(), fallen, slain);
                break;
            }
        }
    }

    /** The house's boldest untitled adult (titles change hands only by succession). */
    private static Optional<Person> hero(Index ix, HouseId h, Set<Integer> fallen) {
        return ix.members(h).stream()
                .filter(p -> ix.adult(p) && ix.heldBy(p.id()).isEmpty() && !fallen.contains(p.id().v()))
                .max(Comparator.comparingInt(Beasts::valour).thenComparing(p -> -p.bornTurn())
                        .thenComparing(Person::id, Comparator.reverseOrder()));
    }

    /** 60, +20 each for pride and ambition, +15 a siege taken, +40 a beast slain before. */
    static int valour(Person p) {
        return 60 + (p.has(TraitTag.PROUD) ? 20 : 0) + (p.has(TraitTag.AMBITIOUS) ? 20 : 0)
                + 15 * (int) p.deedCount("siege") + 40 * (int) p.deedCount("beast");
    }

    private static void fight(Ctx x, Beast b, Person hero, Set<Integer> fallen, Set<Integer> slain) {
        BeastKind k = x.c.beast(b.kind());
        Site lair = x.ix.sites().get(b.lair());
        List<Cause> why = List.of(lair.made());
        int v = valour(hero);
        if (x.roll(hero.id().v(), 6) * (v + k.might()) < v) {
            BeastSlain won = x.emit(new BeastSlain(x.head(60, b.land(), why, hero.id().v(), b.id().v()).at(lair),
                    b.id(), hero.id()));
            slain.add(b.id().v());
            x.emit(new SiteFell(x.head(0, b.land(), List.of(won.cause()), b.id().v()).at(lair), lair.id(),
                    Site.How.CLEARED));
            if (hero.epithetKey().isEmpty()) {
                x.emit(new EpithetEarned(x.head(40, b.land(), List.of(won.cause()), hero.id().v()).at(lair),
                        hero.id(), k.epithet()));
            }
        } else {
            fallen.add(hero.id().v());
            x.emit(new PersonDied(x.head(35, b.land(), why, hero.id().v(), b.id().v()).at(lair), hero.id(),
                    Death.BEAST));
        }
    }

    // --- raids ---

    private static void raid(Ctx x, Set<Integer> fallen, Set<Integer> slain) {
        Index ix = x.ix;
        Set<Integer> struck = new HashSet<>();
        for (RealmEvent e : x.prior) {
            if (e instanceof SiegeSettled s && s.outcome() == Outcome.RAZED) struck.add(s.town().v());
        }
        for (Beast b : ix.s.beasts()) {
            if (!b.alive() || slain.contains(b.id().v())) continue;
            BeastKind k = x.c.beast(b.kind());
            if (x.roll(b.id().v(), 4) * 1000 >= k.raidPermille()) continue;
            Optional<TownView> prey = prey(x, b, k, struck);
            if (prey.isEmpty()) continue;
            struck.add(prey.get().id().v());
            fall(x, b, prey.get(), fallen);
        }
    }

    /** The nearest town in reach that is not a player's nor near one; of equals, one by the dice. */
    private static Optional<TownView> prey(Ctx x, Beast b, BeastKind k, Set<Integer> struck) {
        int best = Integer.MAX_VALUE;
        List<TownView> near = new ArrayList<>();
        for (TownView t : x.ix.w.towns()) {
            if (t.player() || t.nearPlayers() || struck.contains(t.id().v())) continue;
            int hops = x.ix.geo.hops(b.land(), t.land());
            if (hops > k.reach() || hops > best) continue;
            if (hops < best) near.clear();
            best = hops;
            near.add(t);
        }
        if (near.isEmpty()) return Optional.empty();
        near.sort(Comparator.comparing(TownView::id));
        return Optional.of(near.get(x.pick(b.id().v(), 7, near.size())));
    }

    private static void fall(Ctx x, Beast b, TownView t, Set<Integer> fallen) {
        Index ix = x.ix;
        Optional<Holding> barony = ix.barony(t.land());
        Optional<HouseId> wronged = barony.flatMap(ix::houseOf);
        int dead = Math.max(1, t.population() * RAID_DEAD / 100);
        boolean spared = barony.map(Holding::chartered).orElse(false);
        boolean razed = t.rank() == TownRank.HAMLET && t.population() - dead < 3 && !spared;
        Optional<CultureId> named = b.namer().isPresent() ? Optional.empty() : barony.map(Holding::culture);
        List<Cause> why = List.of(ix.sites().get(b.lair()).made());
        long[] figures = wronged.map(h -> new long[]{b.id().v(), t.id().v(), h.v()})
                .orElse(new long[]{b.id().v(), t.id().v()});
        BeastRaided ev = x.emit(new BeastRaided(x.head(razed ? 45 : 35, t.land(), why, figures), b.id(), t.id(),
                wronged, dead, razed, named));
        if (razed) {
            x.dwelling(t.land()).filter(s -> s.settlement() && s.standing()).ifPresent(s ->
                    x.emit(new SiteFell(x.head(0, t.land(), List.of(ev.cause()), t.id().v()).at(s), s.id(),
                            Site.How.RAVAGED)));
        }
        if (wronged.isEmpty() || x.roll(ev.id(), 8) * 1000 >= KIN_PERMILLE) return;
        ix.members(wronged.get()).stream()
                .filter(p -> ix.adult(p) && ix.heldBy(p.id()).isEmpty() && !fallen.contains(p.id().v()))
                .findFirst().ifPresent(p -> {
                    fallen.add(p.id().v());
                    x.emit(new PersonDied(x.head(30, t.land(), List.of(ev.cause()), p.id().v()).like(ev.head()),
                            p.id(), Death.BEAST));
                });
    }

    // --- waking ---

    private static void wake(Ctx x, int slainNow) {
        Index ix = x.ix;
        int awake = (int) ix.s.beasts().stream().filter(Beast::alive).count() - slainNow;
        int cap = Math.max(1, ix.geo.lands().size() / LANDS_PER_BEAST);
        Set<String> taken = new HashSet<>();
        for (Site s : ix.s.sites()) {
            // A crypt does not keep a beast out of its cave (Ian, 2026-12-14, #1562): every house digs one, and with
            // the demesne limit raising more houses the crypts had taken every den.
            boolean holds = s.kind() == Site.Kind.LAIR
                    || (s.standing() && s.feature().isPresent() && s.kind() != Site.Kind.TOMB);
            if (holds) taken.add(key(s.land(), s.feature()));
        }
        for (BeastKind k : x.c.beasts()) {
            if (awake >= cap) return;
            List<Den> dens = dens(ix, k, taken);
            List<Den> struck = dens.stream().filter(d -> starfall(ix, d)).toList();
            long subject = Dice.hash(0, k.id().hashCode(), 0, SALT);
            if (struck.isEmpty() && x.roll(subject, 1) * 1000 >= k.wakePermille()) continue;
            List<Den> from = struck.isEmpty() ? dens : struck;
            if (from.isEmpty()) continue;
            Den d = from.get(x.pick(subject, 2, from.size()));
            taken.add(key(d.land(), d.feature()));
            awake++;
            BeastId id = new BeastId(x.newId());
            Site.Plan lair = new Site.Plan(Site.Kind.LAIR, d.land(), d.slot(), d.feature(), Beast.WILD,
                    Optional.empty());
            Head h = x.place(lair, x.head(45, d.land(), id.v()));
            Optional<CultureId> namer = ix.barony(d.land()).map(Holding::culture);
            x.emit(new BeastWoke(h, new Beast(id, k.id(), d.land(), h.site().orElseThrow(), x.turn, namer, List.of(),
                    Optional.empty())));
        }
    }

    /** Where this kind may den: its features on every land, then the ruins on lands no settlement stands on. */
    static List<Den> dens(Index ix, BeastKind k, Set<String> taken) {
        List<Den> out = new ArrayList<>();
        List<Land> lands = new ArrayList<>(ix.geo.lands());
        lands.sort(Comparator.comparing(Land::id));
        for (Land l : lands) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < l.features().size(); i++) {
                String key = key(l.id(), Optional.of(i));
                if (k.densAt(l.feature(i).kind()) && !taken.contains(key) && seen.add(key)) {
                    out.add(new Den(l.id(), Optional.empty(), Optional.of(i)));
                }
            }
            List<Site> on = ix.sites().on(l.id());
            if (!k.ruins() || on.stream().anyMatch(s -> s.settlement() && s.standing())) continue;
            for (Site s : on) {
                String key = key(l.id(), s.feature());
                if (s.settlement() && !taken.contains(key) && seen.add(key)) {
                    out.add(new Den(l.id(), s.slot(), s.feature()));
                }
            }
        }
        return out;
    }

    /** A Starfall struck this den's crater this season. */
    private static boolean starfall(Index ix, Den d) {
        return d.feature().filter(i -> ix.geo.land(d.land()).feature(i).is(Feature.Kind.CRATER)).isPresent()
                && ix.w.shocks().stream()
                .anyMatch(s -> s.kind() == Shock.Kind.STARFALL && s.lands().contains(d.land()));
    }

    private static String key(LandId land, Optional<Integer> feature) {
        return land.v() + ":" + feature.map(String::valueOf).orElse("-");
    }
}
