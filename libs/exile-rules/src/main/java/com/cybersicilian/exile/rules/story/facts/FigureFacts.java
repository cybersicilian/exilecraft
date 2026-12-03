package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.Inner.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a figure's facts make true, field by field: the options their inner life is picked from. Each option cites the
 * event behind it; a deed (a grudge sworn, a parent slain) comes before a leaning of character, which cites the first
 * event the figure is in. A figure the history never told of gets no options.
 */
final class FigureFacts {
    /** A value a figure's facts allow, the event that makes it true, whom it names, and whether a deed drew it. */
    record Option<E extends Enum<E>>(E value, long event, Optional<Ref> about, boolean deed) {
        StoryFact.Pick<E> pick() { return new StoryFact.Pick<>(value, event, about); }
    }

    /** Every field's options for one figure. */
    record Options(long anchor, List<Option<Want>> want, List<Option<Wound>> wound, List<Option<Fear>> fear,
                   List<Option<Secret>> secret, List<Option<Voice>> voice, List<Option<Habit>> habit) {
    }

    private final StoryWorld w;
    private final Map<Integer, Long> first = new HashMap<>();
    private final Map<Integer, PersonDied> died = new HashMap<>();
    private final Map<Integer, PlotHatched> plots = new HashMap<>();
    private final Set<Integer> exposed = new HashSet<>();
    private final Map<Integer, Grudge> grudges = new HashMap<>();
    private final Set<Integer> settled = new HashSet<>();
    private final List<RealmEvent> told;

    FigureFacts(StoryWorld w) {
        this.w = w;
        this.told = w.history();
        for (RealmEvent e : told) {
            switch (e) {
                case PersonBorn b -> mention(b.person().id(), e);
                case HeirSucceeded h -> mention(h.heir(), e);
                case Married m -> { mention(m.a(), e); mention(m.b(), e); }
                case EpithetEarned x -> mention(x.person(), e);
                case BeastSlain x -> mention(x.hero(), e);
                case HouseRaised x -> mention(x.founder().id(), e);
                case PersonDied d -> died.put(d.person().v(), d);
                case PlotHatched p -> { plots.put(p.plot().id().v(), p); mention(p.plot().plotter(), e); }
                case PlotFound f -> exposed.add(f.plot().v());
                case PlotAbandoned a -> exposed.add(a.plot().v());
                case GrudgeSworn g -> grudges.put(g.grudge().id().v(), g.grudge());
                case GrudgeSettled g -> settled.add(g.grudge().v());
                default -> { }
            }
        }
    }

    private void mention(PersonId p, RealmEvent e) {
        first.putIfAbsent(p.v(), e.id());
    }

    /** The figure's options; empty when the history never told of them. */
    Optional<Options> of(Person p) {
        Long anchor = first.get(p.id().v());
        if (anchor == null) return Optional.empty();
        HouseId h = p.house();
        List<Option<Want>> want = new ArrayList<>();
        List<Option<Wound>> wound = new ArrayList<>();
        List<Option<Fear>> fear = new ArrayList<>();
        List<Option<Secret>> secret = new ArrayList<>();
        List<Option<Voice>> voice = new ArrayList<>();
        List<Option<Habit>> habit = new ArrayList<>();
        Set<Integer> held = new HashSet<>();
        w.ix.heldBy(p.id()).forEach(x -> held.add(x.id().v()));

        for (PersonId kin : kin(p)) {
            PersonDied d = died.get(kin.v());
            if (d == null || d.turn() < p.bornTurn()) continue;
            Ref k = Ref.of(kin);
            boolean parent = p.mother().equals(Optional.of(kin)) || p.father().equals(Optional.of(kin));
            boolean spouse = p.spouse().equals(Optional.of(kin));
            switch (d.death()) {
                case MURDER -> { add(wound, Wound.KIN_MURDERED, d, k); add(want, Want.JUSTICE, d, k); }
                case WAR, BEAST -> add(wound, parent ? Wound.PARENT_SLAIN : spouse ? Wound.SPOUSE_LOST : Wound.CHILD_LOST, d, k);
                default -> add(wound, parent ? Wound.PARENT_LOST : spouse ? Wound.SPOUSE_LOST : Wound.CHILD_LOST, d, k);
            }
            lean(voice, Voice.GRIEVING, d);
            add(habit, Habit.VISITS_THE_CRYPT, d, k);
        }
        for (RealmEvent e : told) {
            switch (e) {
                case GrudgeSworn g when g.grudge().holder().equals(h) && g.turn() >= p.bornTurn() -> {
                    Ref against = Ref.of(g.grudge().against());
                    if (!settled.contains(g.grudge().id().v())) add(want, Want.VENGEANCE, e, against);
                    if (g.grudge().tag() == Grudge.Tag.SACKED) add(wound, Wound.HOME_SACKED, e, against);
                    if (g.grudge().tag() == Grudge.Tag.BETRAYED) add(wound, Wound.BETRAYED, e, against);
                }
                case GrudgeSworn g when g.grudge().against().equals(h) && !settled.contains(g.grudge().id().v()) ->
                        add(fear, Fear.REPRISAL, e, Ref.of(g.grudge().holder()));
                case GrudgeFaded g when grudges.containsKey(g.grudge().v())
                        && grudges.get(g.grudge().v()).holder().equals(h) ->
                        add(secret, Secret.OLD_GRUDGE, e, Ref.of(grudges.get(g.grudge().v()).against()));
                case ClaimGained c when c.claim().house().equals(h) && !heldByHouse(c.claim().on(), h) ->
                        add(want, Want.THE_CLAIM, e, Ref.of(c.claim().on()));
                case ClaimGained c when held.contains(c.claim().on().v()) && !c.claim().house().equals(h) ->
                        add(fear, Fear.A_RIVAL_CLAIM, e, Ref.of(c.claim().house()));
                case Contested c when held.contains(c.holding().v()) && !c.claimant().equals(h) ->
                        add(fear, Fear.A_RIVAL_CLAIM, e, Ref.of(c.claimant()));
                case HeirSucceeded s when s.heir().equals(p.id()) && held.contains(s.holding().v()) -> {
                    add(want, Want.TO_HOLD, e, Ref.of(s.holding()));
                    if (s.legitimacy() < 100) add(secret, Secret.THIN_TITLE, e, Ref.of(s.holding()));
                }
                case Usurped u when u.from().equals(Optional.of(p.id())) -> {
                    add(want, Want.RESTORATION, e, Ref.of(u.title().id()));
                    add(wound, Wound.DISPOSSESSED, e, Ref.of(u.title().id()));
                }
                case Usurped u when u.from().isPresent() && u.title().holder().equals(Optional.of(p.id())) ->
                        add(secret, Secret.TAKEN_TITLE, e, Ref.of(u.title().id()));
                case WarDeclared x when w.war(x.war().id().v()).isPresent()
                        && (x.war().attacker().equals(h) || x.war().defender().equals(h)) -> {
                    boolean attacks = x.war().attacker().equals(h);
                    if (attacks) add(want, Want.VICTORY, e, Ref.of(x.war().defender()));
                    else add(fear, Fear.DEFEAT, e, Ref.of(x.war().attacker()));
                    add(habit, Habit.TELLS_OF_THE_WAR, e, Ref.of(x.war().id()));
                }
                case BeastSlain b when b.hero().equals(p.id()) -> {
                    lean(voice, Voice.BOASTFUL, e);
                    add(habit, Habit.KEEPS_A_TROPHY, e, Ref.of(b.beast()));
                }
                case BeastRaided b when b.wronged().equals(Optional.of(h)) && b.turn() >= p.bornTurn()
                        && w.beast(b.beast()).filter(x -> x.alive()).isPresent() ->
                        add(fear, Fear.THE_BEAST, e, Ref.of(b.beast()));
                case EpithetEarned x when x.person().equals(p.id()) -> lean(voice, Voice.BOASTFUL, e);
                case PlotFound f when plots.containsKey(f.plot().v()) -> {
                    Plot plot = plots.get(f.plot().v()).plot();
                    if (plot.victim().equals(Optional.of(p.id()))) {
                        add(fear, Fear.THE_BLADE, e, Ref.of(plot.plotter()));
                        add(habit, Habit.SLEEPS_ARMED, e, null);
                    }
                }
                default -> { }
            }
        }
        plots.values().stream().filter(x -> x.plot().plotter().equals(p.id()) && !exposed.contains(x.plot().id().v()))
                .forEach(x -> {
                    Ref victim = x.plot().victim().<Ref>map(Ref::of).orElse(Ref.of(x.plot().against()));
                    add(secret, Secret.PLOTTING, x, victim);
                    add(fear, Fear.EXPOSURE, x, null);
                });
        for (Artifact a : w.s.artifacts()) {
            if (a.holder().equals(Optional.of(h)) && !a.life().isEmpty() && a.life().get(a.life().size() - 1).eventId() >= 0) {
                w.event(a.life().get(a.life().size() - 1).eventId()).ifPresent(e -> add(habit, Habit.WEARS_THE_HEIRLOOM, e, Ref.of(a.id())));
            } else if (!a.holder().equals(Optional.of(h)) && w.holders(a.id()).contains(h)) {
                w.lastMove(a.id()).ifPresent(m -> add(want, Want.THE_HEIRLOOM, m, Ref.of(a.id())));
            }
        }
        for (TraitTag t : p.traits()) {
            Want.of(t).ifPresent(v -> trait(want, v, anchor));
            trait(voice, Voice.of(t), anchor);
            Habit.of(t).ifPresent(v -> trait(habit, v, anchor));
            trait(fear, switch (t) {
                case PROUD, AMBITIOUS -> Fear.OBSCURITY;
                case GREEDY -> Fear.WANT;
                default -> Fear.IDLENESS;
            }, anchor);
        }
        if (want.isEmpty()) trait(want, Want.PEACE, anchor);
        if (wound.isEmpty()) trait(wound, Wound.UNHURT, anchor);
        if (fear.isEmpty()) trait(fear, Fear.IDLENESS, anchor);
        if (secret.isEmpty()) trait(secret, Secret.NOTHING, anchor);
        if (voice.isEmpty()) trait(voice, Voice.PLAIN, anchor);
        trait(habit, Habit.HUNTS, anchor);
        if (habit.stream().map(Option::value).distinct().count() < 2) trait(habit, Habit.RIDES_THE_BOUNDS, anchor);
        return Optional.of(new Options(anchor, want, wound, fear, secret, voice, habit));
    }

    /** Parents, spouse and children, living or dead. */
    private List<PersonId> kin(Person p) {
        List<PersonId> out = new ArrayList<>(w.ix.parents(p.id()));
        p.spouse().ifPresent(out::add);
        w.ix.children(p.id()).forEach(c -> out.add(c.id()));
        return out;
    }

    private boolean heldByHouse(HoldingId on, HouseId h) {
        Holding x = w.ix.holding(on);
        return x == null || x.holder().map(w.ix::person).filter(q -> q != null && q.house().equals(h)).isPresent();
    }

    /** A deed's option, when whom it names is in the ledger; one per value and subject, the latest kept. */
    private <E extends Enum<E>> void add(List<Option<E>> to, E v, RealmEvent e, Ref about) {
        if (about != null && !w.resolves(about)) return;
        Optional<Ref> a = Optional.ofNullable(about);
        to.removeIf(o -> o.value() == v && o.about().equals(a));
        to.add(new Option<>(v, e.id(), a, true));
    }

    /** A deed that colours how they are rather than what drives them: offered beside their leanings, not before. */
    private static <E extends Enum<E>> void lean(List<Option<E>> to, E v, RealmEvent e) {
        to.removeIf(o -> o.value() == v);
        to.add(new Option<>(v, e.id(), Optional.empty(), false));
    }

    private static <E extends Enum<E>> void trait(List<Option<E>> to, E v, long anchor) {
        if (to.stream().noneMatch(o -> o.value() == v)) to.add(new Option<>(v, anchor, Optional.empty(), false));
    }
}
