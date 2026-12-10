package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastRaided;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastWoke;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseEnded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Usurped;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.WarDeclared;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.story.Deed.Kind;
import com.cybersicilian.exile.rules.story.Reply.Does;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Road encounters (docs/exile-ai.md § Events, #1699): scenes met on Via Romana roads and near sites, read from the
 * season's ledger. Each cites the facts it rests on, casts real people of the ledger, offers one choice by a verb
 * the pack has and lands the choice as a deed. Pure: the game spawns a scene near a player on the road at its
 * {@link Scene#where} land, and despawns it behind them.
 */
public final class Scenes {
    private Scenes() {
    }

    /** The scenes' catalogue, with the verbs each offers. */
    public enum SceneKind {
        /** A courier with a letter for the player: an event that finds them anywhere ({@link Happening.Delivery#LETTER}). */
        COURIER,
        /** A funeral procession of a figure who died this season. */
        PROCESSION,
        /** A caravan raided: a town's loot taken in a siege. */
        RAIDED_CARAVAN,
        /** A deposed ruler on the run. */
        FUGITIVE,
        /** Men of rival houses at their war's start. */
        DUEL,
        /** The people of a house that ended, at a camp. */
        EXILES,
        /** Pilgrims to a place the history made. */
        PILGRIMS,
        /** A beast's track to its lair. */
        BEAST_TRACK
    }

    /** One way to meet a scene: its verb, and the deed it lands, if any. */
    public record Choice(Does does, Optional<Deed> deed) {
    }

    /**
     * @param id      tells two scenes of a kind apart; the event's id, or the letter's
     * @param where   the land whose roads it is met on
     * @param choices two or three; the last is walking past
     */
    public record Scene(SceneKind kind, String id, List<Fact> facts, List<Cast> cast, Optional<LandId> where,
                        List<Choice> choices) {
        public Scene {
            facts = List.copyOf(facts);
            cast = List.copyOf(cast);
            choices = List.copyOf(choices);
        }
    }

    /**
     * The season's scenes for this player, at most {@code limit} (the event budget), a kind's first before a second of
     * it so the roads vary. {@code letters} are the season's events ({@link Happenings#find}); letters become couriers.
     */
    public static List<Scene> find(Circle c, List<Happening> letters, int limit) {
        List<Scene> all = new ArrayList<>();
        for (RealmEvent e : c.season()) read(c, e).ifPresent(all::add);
        letters.stream().filter(h -> h.kind().delivery() == Happening.Delivery.LETTER).forEach(h -> all.add(courier(h)));
        all.sort(Comparator.comparing(Scene::id));
        List<Scene> out = new ArrayList<>();
        for (int round = 0; out.size() < limit && out.size() < all.size(); round++) {
            for (SceneKind k : SceneKind.values()) {
                if (out.size() >= limit) break;
                List<Scene> ofKind = all.stream().filter(s -> s.kind() == k).toList();
                if (round < ofKind.size()) out.add(ofKind.get(round));
            }
        }
        return out;
    }

    private static Scene courier(Happening h) {
        List<Choice> ch = new ArrayList<>();
        ch.add(new Choice(Does.TAKE, Optional.empty()));
        ch.add(new Choice(Does.REFUSE, Optional.empty()));
        return new Scene(SceneKind.COURIER, "letter:" + h.id(), h.facts(), h.cast(), Optional.empty(), ch);
    }

    private static Optional<Scene> read(Circle c, RealmEvent e) {
        Fact told = new Fact.Told(e.id());
        LandId at = e.head().where();
        return switch (e) {
            case PersonDied d when c.w().person(d.person()).isPresent() -> scene(SceneKind.PROCESSION, e, at,
                    List.of(new Cast(Role.FALLEN, Ref.of(d.person()))),
                    new Choice(Does.ATTEND, Optional.empty()), new Choice(Does.DECLINE, Optional.empty()));
            case SiegeSettled s when s.lootCopper() > 0 -> scene(SceneKind.RAIDED_CARAVAN, e, at,
                    List.of(new Cast(Role.TOWN, Ref.of(s.town()))),
                    new Choice(Does.GUARD, Optional.of(Deed.of(Kind.TOWN_RELIEVED, Ref.of(s.town())))),
                    new Choice(Does.DECLINE, Optional.empty()));
            case Usurped u when u.from().isPresent() && c.w().person(u.from().get()).isPresent() -> scene(
                    SceneKind.FUGITIVE, e, at, List.of(new Cast(Role.FIGURE, Ref.of(u.from().get()))),
                    new Choice(Does.SHELTER, Optional.empty()), new Choice(Does.DECLINE, Optional.empty()));
            case WarDeclared w -> scene(SceneKind.DUEL, e, at,
                    List.of(new Cast(Role.ATTACKER, Ref.of(w.war().attacker())),
                            new Cast(Role.DEFENDER, Ref.of(w.war().defender()))),
                    new Choice(Does.MEDIATE, Optional.of(Deed.of(Kind.PEACE_CARRIED, Ref.of(w.war().id())))),
                    new Choice(Does.SIDE, Optional.of(Deed.of(Kind.SIDE_TAKEN, Ref.of(w.war().id())))),
                    new Choice(Does.DECLINE, Optional.empty()));
            case HouseEnded h -> scene(SceneKind.EXILES, e, at, List.of(new Cast(Role.TARGET, Ref.of(h.house()))),
                    new Choice(Does.SHELTER, Optional.empty()), new Choice(Does.DECLINE, Optional.empty()));
            case SiteMade s -> scene(SceneKind.PILGRIMS, e, at, List.of(new Cast(Role.SITE, Ref.of(s.site().id()))),
                    new Choice(Does.GO, Optional.empty()), new Choice(Does.DECLINE, Optional.empty()));
            case BeastWoke b -> scene(SceneKind.BEAST_TRACK, e, at,
                    List.of(new Cast(Role.BEAST, Ref.of(b.beast().id())), new Cast(Role.SITE, Ref.of(b.beast().lair()))),
                    new Choice(Does.FIGHT, Optional.empty()), new Choice(Does.DECLINE, Optional.empty()));
            case BeastRaided b -> scene(SceneKind.BEAST_TRACK, e, at,
                    List.of(new Cast(Role.BEAST, Ref.of(b.beast())), new Cast(Role.TOWN, Ref.of(b.town()))),
                    new Choice(Does.FIGHT, Optional.empty()), new Choice(Does.DECLINE, Optional.empty()));
            default -> Optional.empty();
        };
    }

    private static Optional<Scene> scene(SceneKind k, RealmEvent e, LandId at, List<Cast> cast, Choice... choices) {
        return Optional.of(new Scene(k, k + ":" + e.id(), List.of(new Fact.Told(e.id())), cast,
                at.equals(LandId.NONE) ? Optional.empty() : Optional.of(at), List.of(choices)));
    }
}
