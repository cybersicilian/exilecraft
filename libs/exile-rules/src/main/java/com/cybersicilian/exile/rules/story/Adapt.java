package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.story.Adapted.Closure;
import com.cybersicilian.exile.rules.story.Adapted.Recast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Stories that adapt (docs/exile-ai.md § When the cast dies, #1695). Nobody is essential: when someone in a questline
 * dies, a war ends or an heirloom changes hands, the questline is read against the world as it is now. A dead
 * person's part passes to whoever carries it (the house's ruler, else the eldest living child, else the spouse, else
 * the house's eldest), as the realm passes grudges and titles. Roads that needed the dead drop. What is left must
 * pass {@link Checks} again, or the questline closes with a typed reason. Pure and deterministic.
 */
public final class Adapt {
    private Adapt() {
    }

    /** Parts that pass to a successor when their holder dies. A witness, a figure and the fallen do not. */
    private static final Set<Role> PASSES = EnumSet.of(Role.PATRON, Role.TARGET, Role.RIVAL, Role.CLAIMANT,
            Role.HOLDER, Role.HEIR, Role.LIEGE, Role.ATTACKER, Role.DEFENDER);

    public static List<Adapted> all(List<Questline> open, StoryWorld now) {
        return open.stream().map(q -> adapt(q, now)).toList();
    }

    public static Adapted adapt(Questline q, StoryWorld w) {
        Optional<Closure> settled = settledByWorld(q, w);
        if (settled.isPresent()) return Adapted.closed(q, settled.get(), List.of(), List.of());

        Map<Ref, Ref> swap = new HashMap<>();
        List<Recast> recast = new ArrayList<>();
        Set<Ref> playing = new HashSet<>();
        q.cast().stream().map(Cast::ref).filter(r -> r instanceof Ref.PersonRef && w.alive(r)).forEach(playing::add);
        for (Cast k : q.cast()) {
            if (!(k.ref() instanceof Ref.PersonRef p) || w.alive(p) || k.role() == Role.FALLEN) continue;
            if (k.role() == Role.FIGURE) return Adapted.closed(q, Closure.FIGURE_DIED, recast, List.of());
            if (!PASSES.contains(k.role()) || swap.containsKey(p)) continue;
            Optional<PersonId> next = successor(p.id(), w);
            if (next.isEmpty()) {
                if (k.role() == Role.PATRON) return Adapted.closed(q, Closure.PATRON_LINE_ENDED, recast, List.of());
                continue;
            }
            Ref to = Ref.of(next.get());
            if (!playing.add(to)) return Adapted.closed(q, Closure.SETTLED, recast, List.of());
            swap.put(p, to);
            recast.add(new Recast(k.role(), p, to));
        }
        Optional<Closure> home = heirloom(q, w, swap, recast, playing);
        if (home.isPresent()) return Adapted.closed(q, home.get(), recast, List.of());

        List<String> dropped = new ArrayList<>();
        Questline r = dropDead(swap(q, swap), w, dropped);
        if (recast.isEmpty() && dropped.isEmpty()) {
            return Checks.check(q, w).isEmpty() ? Adapted.stands(q)
                    : Adapted.closed(q, Closure.TOO_FEW_ROADS, recast, dropped);
        }
        if (!Checks.check(r, w).isEmpty()) return Adapted.closed(q, Closure.TOO_FEW_ROADS, recast, dropped);
        return new Adapted(r, Adapted.Fate.RECAST, recast, dropped, Optional.empty());
    }

    /** What the world settled on its own: a war that ended, a beast slain, a patron's house that died out, a plot
     * that came to light (or died with its plotter) before anyone ran it down. */
    private static Optional<Closure> settledByWorld(Questline q, StoryWorld w) {
        if (q.cast().stream().anyMatch(c -> c.ref() instanceof Ref.WarRef x && !w.resolves(x))) {
            return Optional.of(Closure.WAR_ENDED);
        }
        if (q.role(Role.BEAST).filter(b -> !w.alive(b)).isPresent()) return Optional.of(Closure.BEAST_SLAIN);
        Optional<HouseId> patronHouse = q.role(Role.PATRON)
                .flatMap(p -> p instanceof Ref.PersonRef x ? w.houseOf(x.id()) : Optional.empty());
        if (patronHouse.isPresent() && !w.living(patronHouse.get())) return Optional.of(Closure.PATRON_LINE_ENDED);
        Hook.Kind k = q.hook().kind();
        if ((k == Hook.Kind.PLOT_AFOOT || k == Hook.Kind.MURDER_UNSOLVED) && !Intrigues.stillSecret(q.hook(), w)) {
            return Optional.of(Closure.SETTLED);
        }
        return Optional.empty();
    }

    /**
     * Who carries a dead person's part now: their house's ruler, else their eldest living child, else their living
     * spouse, else the eldest living member of their house. Empty when the line is gone.
     */
    static Optional<PersonId> successor(PersonId dead, StoryWorld w) {
        Optional<HouseId> house = w.houseOf(dead);
        Optional<PersonId> ruler = house.flatMap(w::ruler).map(Person::id).filter(x -> !x.equals(dead));
        if (ruler.isPresent()) return ruler;
        Optional<PersonId> child = w.ix.children(dead).stream().filter(Person::alive).map(Person::id).findFirst();
        if (child.isPresent()) return child;
        Optional<PersonId> spouse = w.person(dead).flatMap(Person::spouse).filter(w::alive);
        if (spouse.isPresent()) return spouse;
        return house.flatMap(h -> w.s.people().stream().filter(p -> p.alive() && p.house().equals(h))
                .min(Comparator.comparingInt(Person::bornTurn).thenComparingInt(p -> p.id().v())).map(Person::id));
    }

    /**
     * A recovery follows its heirloom: back with the patron's house, it closes; held by another house now, the rival
     * is that house's ruler.
     */
    private static Optional<Closure> heirloom(Questline q, StoryWorld w, Map<Ref, Ref> swap, List<Recast> recast,
                                              Set<Ref> playing) {
        if (q.hook().kind() != Hook.Kind.HEIRLOOM_LOST && q.hook().kind() != Hook.Kind.HEIRLOOM_TAKEN) {
            return Optional.empty();
        }
        Optional<Artifact> prize = q.role(Role.PRIZE)
                .flatMap(r -> r instanceof Ref.ArtifactRef a ? w.artifact(a.id()) : Optional.empty());
        Optional<HouseId> holder = prize.flatMap(Artifact::holder);
        Optional<HouseId> patron = q.role(Role.PATRON).map(r -> swap.getOrDefault(r, r))
                .flatMap(r -> r instanceof Ref.PersonRef p ? w.houseOf(p.id()) : Optional.empty());
        if (holder.isPresent() && holder.equals(patron)) return Optional.of(Closure.HEIRLOOM_HOME);
        Optional<Ref> rival = q.role(Role.RIVAL).map(r -> swap.getOrDefault(r, r));
        if (holder.isEmpty() || rival.isEmpty() || !(rival.get() instanceof Ref.PersonRef rp)) return Optional.empty();
        if (w.houseOf(rp.id()).equals(holder)) return Optional.empty();
        Optional<Person> now = w.ruler(holder.get());
        if (now.isEmpty()) return Optional.empty();
        Ref to = Ref.of(now.get().id());
        if (!playing.add(to)) return Optional.of(Closure.SETTLED);
        Ref from = q.role(Role.RIVAL).orElseThrow();
        swap.put(from, to);
        recast.removeIf(x -> x.role() == Role.RIVAL);
        recast.add(new Recast(Role.RIVAL, from, to));
        return Optional.empty();
    }

    /** The questline with every part passed on: in the cast, the objectives and the deeds. */
    static Questline swap(Questline q, Map<Ref, Ref> m) {
        if (m.isEmpty()) return q;
        UnaryOperator<Ref> f = r -> m.getOrDefault(r, r);
        UnaryOperator<Objective> o = x -> new Objective(x.verb(), f.apply(x.target()), x.at(), x.with().map(f),
                x.carry());
        UnaryOperator<Deed> d = x -> new Deed(x.kind(), f.apply(x.subject()), x.object().map(f));
        List<Cast> cast = q.cast().stream().map(c -> new Cast(c.role(), f.apply(c.ref()))).toList();
        UnaryOperator<Ending> e = x -> new Ending(x.key(), x.verb(), x.objectives().stream().map(o).toList(),
                x.deeds().stream().map(d).toList(), x.rewards());
        List<Undertaking> us = q.undertakings().stream().map(u -> new Undertaking(u.beat(), u.key(),
                u.stages().stream().map(s -> new Undertaking.Stage(s.objectives().stream().map(o).toList())).toList(),
                u.rewards(), u.choice().stream().map(e).toList())).toList();
        return q.with(cast, us, q.endings().stream().map(e).toList());
    }

    /** Drops the endings, choices and stages that need someone dead (a witness to talk to, a claimant to escort). */
    private static Questline dropDead(Questline q, StoryWorld w, List<String> dropped) {
        Predicate<Ref> dead = r -> r instanceof Ref.PersonRef && !w.alive(r);
        Predicate<Objective> needsDead = o -> dead.test(o.target()) || o.with().filter(dead).isPresent();
        Set<String> gone = new LinkedHashSet<>();
        List<Ending> es = new ArrayList<>();
        for (Ending e : q.endings()) {
            if (e.objectives().stream().anyMatch(needsDead)) gone.add(e.key());
            else es.add(e);
        }
        List<Undertaking> us = new ArrayList<>();
        for (Undertaking u : q.undertakings()) {
            List<Undertaking.Stage> st = u.stages().stream()
                    .filter(s -> s.objectives().stream().noneMatch(needsDead)).toList();
            if (st.size() < u.stages().size()) gone.add(u.key());
            List<Ending> choice = new ArrayList<>();
            for (Ending e : u.choice()) {
                if (e.objectives().stream().anyMatch(needsDead)) gone.add(e.key());
                else choice.add(e);
            }
            if (!st.isEmpty()) us.add(new Undertaking(u.beat(), u.key(), st, u.rewards(), choice));
        }
        dropped.addAll(gone);
        if (gone.isEmpty()) return q;
        return q.with(q.cast(), us, es);
    }
}
