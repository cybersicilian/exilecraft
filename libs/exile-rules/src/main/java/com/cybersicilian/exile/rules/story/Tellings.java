package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.cybersicilian.exile.rules.story.Role.*;
import static com.cybersicilian.exile.rules.story.Tenor.*;

/**
 * The ways a lead can be told: every tenor and mood its facts allow, each built and checked. Grief needs someone dead,
 * faith a pious hand, greed a greedy one (or something to keep), revenge a wrong; farce is never told over the dead.
 */
final class Tellings {
    private Tellings() {
    }

    private static final Set<Hook.Kind> WRONGS = EnumSet.of(Hook.Kind.KIN_SLAIN, Hook.Kind.TOWN_SACKED,
            Hook.Kind.PARENT_SLAIN, Hook.Kind.PACT_BROKEN, Hook.Kind.HEIRLOOM_TAKEN, Hook.Kind.PLOT_AFOOT,
            Hook.Kind.MURDER_UNSOLVED, Hook.Kind.PLOT_FOUND, Hook.Kind.EPITHET, Hook.Kind.TOWN_RUINED,
            Hook.Kind.BEAST_RAIDED, Hook.Kind.OFFER);
    private static final Set<Role> ASKING = EnumSet.of(PATRON, HEIR, FIGURE, CLAIMANT);
    private static final Set<Role> MINDS = EnumSet.of(PATRON, HEIR, FIGURE, CLAIMANT, TARGET, RIVAL, HOLDER, LIEGE);

    /** Every questline this lead can become; those the checks turn down go to {@code rejected} if none pass. */
    static List<Questline> of(Lead l, StoryWorld w, Director.Config cfg, List<String> rejected) {
        List<Questline> out = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        for (ArcShape shape : l.shapes()) {
            for (Tenor t : tenors(l, shape, w)) {
                Questline q = Arcs.build(l, shape, t, w, cfg);
                List<String> why = Checks.check(q, w);
                if (!why.isEmpty()) bad.add(q.id() + " (" + t + "): " + String.join("; ", why));
                else moods(l, t).forEach(m -> out.add(q.told(Telling.of(t, m))));
            }
        }
        if (out.isEmpty()) rejected.addAll(bad);
        return out;
    }

    /** The tenors a lead's archetype can play and its facts allow. */
    static List<Tenor> tenors(Lead l, ArcShape shape, StoryWorld w) {
        Set<Tenor> plays = switch (l.archetype()) {
            case RECOVERY -> l.has(RIVAL) ? EnumSet.of(REVENGE, GREED, BELONGING, MERCY, DUTY)
                    : EnumSet.of(BELONGING, GREED, DEBT, DUTY, GRIEF, FAITH);
            case VENGEANCE -> EnumSet.of(REVENGE, DUTY, MERCY, DEBT, GRIEF);
            case INVESTIGATION -> EnumSet.of(TRUTH, DUTY, REVENGE, AMBITION, GREED, GRIEF);
            case SUCCESSION -> EnumSet.of(AMBITION, DUTY, BELONGING, TRUTH, GREED);
            case UNREST -> EnumSet.of(DUTY, MERCY, AMBITION, BELONGING, GREED);
            case WAR_LINE -> EnumSet.of(DUTY, MERCY, AMBITION, BELONGING, FAITH);
            case INHERITANCE -> EnumSet.of(BELONGING, GRIEF, AMBITION, DEBT, GREED);
            case BARGAIN -> EnumSet.of(GREED, DEBT, TRUTH, REVENGE, FAITH);
            case BOUNTY -> EnumSet.of(DUTY, MERCY, REVENGE, BELONGING, GRIEF);
            case BOARD -> EnumSet.of(MERCY, DUTY, DEBT, BELONGING, GRIEF, FAITH);
            case FIGURE_ARC -> {
                if (shape == ArcShape.REDEMPTION) yield EnumSet.of(DEBT, MERCY, TRUTH, GRIEF, FAITH);
                yield l.hook().kind() == Hook.Kind.HOUSE_RAISED ? EnumSet.of(BELONGING, AMBITION, DUTY, DEBT, FAITH)
                        : EnumSet.of(REVENGE, MERCY, TRUTH, GRIEF);
            }
            case ORDER_LINE -> throw new IllegalArgumentException("an order line is told as its crisis");
        };
        return plays.stream().filter(t -> allowed(t, l, w)).toList();
    }

    private static boolean allowed(Tenor t, Lead l, StoryWorld w) {
        return switch (t) {
            case GRIEF -> l.has(FALLEN) || l.hook().kind() == Hook.Kind.HOUSE_ENDED || tomb(l, w);
            case FAITH -> minds(l, MINDS, w).stream().anyMatch(p -> p.traits().contains(TraitTag.PIOUS));
            case GREED -> l.has(PRIZE) || l.archetype() == Archetype.BARGAIN
                    || minds(l, MINDS, w).stream().anyMatch(p -> p.traits().contains(TraitTag.GREEDY));
            case REVENGE -> WRONGS.contains(l.hook().kind());
            default -> true;
        };
    }

    /** The moods that can tell this lead in this tenor. */
    static List<Mood> moods(Lead l, Tenor t) {
        return t.moods().stream().filter(m -> switch (m) {
            case FARCE -> !l.has(FALLEN) && !l.has(WAR) && l.archetype() != Archetype.VENGEANCE
                    && l.archetype() != Archetype.BOUNTY;
            case GRAND -> l.has(GOAL) || l.has(WAR) || l.has(BEAST) || l.has(LIEGE) || l.has(PRIZE);
            case EERIE -> l.has(SITE) || l.has(FALLEN) || l.has(BEAST) || l.archetype() == Archetype.BARGAIN
                    || l.archetype() == Archetype.INVESTIGATION;
            default -> true;
        }).toList();
    }

    /** How well a tenor suits who asks, 0..1: the share of their traits that lean to it. */
    static double fit(Lead l, Tenor t, StoryWorld w) {
        List<TraitTag> traits = minds(l, ASKING, w).stream().flatMap(p -> p.traits().stream()).distinct().toList();
        return traits.isEmpty() ? 0 : (double) traits.stream().filter(x -> Tenor.of(x) == t).count() / traits.size();
    }

    /** The moods a shape can close in, best first. */
    static List<Mood> closes(ArcShape s) {
        return switch (s) {
            case RESTORATION -> List.of(Mood.HOPEFUL, Mood.TENDER, Mood.GRAND);
            case BETRAYAL -> List.of(Mood.BITTER, Mood.GRIM, Mood.WRY);
            case SUCCESSION -> List.of(Mood.GRAND, Mood.BITTER, Mood.HOPEFUL);
            case VENGEANCE -> List.of(Mood.GRIM, Mood.BITTER, Mood.TENDER);
            case REDEMPTION -> List.of(Mood.TENDER, Mood.HOPEFUL, Mood.BITTER);
            case CURSE -> List.of(Mood.EERIE, Mood.GRIM, Mood.HOPEFUL);
            case EXILE_AND_RETURN -> List.of(Mood.HOPEFUL, Mood.GRAND, Mood.BITTER);
            case INHERITANCE -> List.of(Mood.TENDER, Mood.GRAND, Mood.WRY);
            case INVESTIGATION -> List.of(Mood.BITTER, Mood.HOPEFUL, Mood.WRY);
        };
    }

    private static boolean tomb(Lead l, StoryWorld w) {
        return l.role(SITE).flatMap(r -> r instanceof Ref.SiteRef s ? w.site(s.id()) : Optional.empty())
                .filter(s -> s.kind() == Site.Kind.TOMB).isPresent();
    }

    private static List<Person> minds(Lead l, Set<Role> roles, StoryWorld w) {
        return l.cast().stream().filter(c -> roles.contains(c.role()))
                .map(c -> c.ref() instanceof Ref.PersonRef p ? w.person(p.id()) : Optional.<Person>empty())
                .flatMap(Optional::stream).distinct().toList();
    }
}
