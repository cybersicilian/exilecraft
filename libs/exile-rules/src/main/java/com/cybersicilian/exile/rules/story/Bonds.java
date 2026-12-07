package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.story.Bond.Kind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * How a player's ties form from what they did (docs/exile-ai.md § Relationships, #1696), read off the ending they
 * chose, the way townsfolk ties form from days together. An ending already says whose standing it raises and lowers
 * and whose title it grants: standing gained with a house warms its ruler, standing lost or a kinsman slain cools them,
 * and a house's title (warden, champion, envoy) swears the player to its ruler. Each figure takes the ending's
 * strongest effect once, so one deed never wrongs a figure twice.
 *
 * <p>Warmth makes a friend, reconciles a rival, and cools a nemesis to a rival; coldness makes a rival, turns a friend
 * or anyone close into one, and a rival wronged again into a nemesis. Wronging a figure the player is sworn to is a
 * deed of its own, {@link Deed.Kind#OATH_BROKEN}. Players' own houses are their own business, never a tie here.
 */
public final class Bonds {
    private Bonds() {
    }

    /** The ties after an ending, and the deeds it adds to its own (an oath broken). */
    public record Result(List<Bond> ties, List<Deed> deeds) {
        public Result {
            ties = List.copyOf(ties);
            deeds = List.copyOf(deeds);
        }
    }

    private enum Effect { WARM, SWORN, COLD }

    public static Result after(UUID player, List<Bond> ties, String questline, Ending e, StoryWorld w) {
        return after(player, ties, questline, e.key(), e.deeds(), e.rewards(), w);
    }

    /** The same for an event's reply (#1698), which lands as an ending does: {@code chosen} is its key. */
    public static Result after(UUID player, List<Bond> ties, String story, String chosen, List<Deed> done,
                               List<Reward> terms, StoryWorld w) {
        Map<Integer, Effect> effects = new TreeMap<>();
        for (Reward r : terms) {
            switch (r) {
                case Reward.Standing s -> ruler(w, s.with().id())
                        .ifPresent(p -> mark(effects, p, s.gained() ? Effect.WARM : Effect.COLD));
                case Reward.Title t when t.of() instanceof Ref.HouseRef h && t.rank() != Reward.Title.Rank.REEVE ->
                        ruler(w, h.id()).ifPresent(p -> mark(effects, p,
                                t.rank() == Reward.Title.Rank.FRIEND ? Effect.WARM : Effect.SWORN));
                default -> { }
            }
        }
        for (Deed d : done) {
            if (d.kind() == Deed.Kind.FIGURE_SLAIN && d.subject() instanceof Ref.PersonRef slain) {
                effects.remove(slain.id().v());
                Adapt.successor(slain.id(), w).filter(k -> playable(w, k)).ifPresent(k -> mark(effects, k, Effect.COLD));
            }
        }
        Map<Integer, Bond> next = new TreeMap<>();
        ties.forEach(b -> next.put(b.other().v(), b));
        List<Deed> deeds = new ArrayList<>(done);
        effects.forEach((id, fx) -> {
            Optional<Bond> old = Optional.ofNullable(next.get(id));
            Optional<Kind> k = step(old.map(Bond::kind), fx);
            if (old.map(Bond::kind).filter(x -> x == Kind.SWORN).isPresent() && fx == Effect.COLD) {
                deeds.add(Deed.of(Deed.Kind.OATH_BROKEN, Ref.of(new PersonId(id))));
            }
            if (k.isEmpty()) next.remove(id);
            else if (old.isEmpty() || old.get().kind() != k.get()) {
                next.put(id, new Bond(player, new PersonId(id), k.get(), story, chosen, w.turn()));
            }
        });
        return new Result(next.values().stream().sorted(Comparator.comparingInt(b -> b.other().v())).toList(), deeds);
    }

    /** The tie a player has with a figure, if any. */
    public static Optional<Bond> with(List<Bond> ties, PersonId other) {
        return ties.stream().filter(b -> b.other().equals(other)).findFirst();
    }

    private static Optional<Kind> step(Optional<Kind> old, Effect fx) {
        if (old.isEmpty()) {
            return Optional.of(switch (fx) {
                case WARM -> Kind.FRIEND;
                case SWORN -> Kind.SWORN;
                case COLD -> Kind.RIVAL;
            });
        }
        Kind k = old.get();
        return switch (fx) {
            case WARM -> k == Kind.RIVAL ? Optional.empty() : Optional.of(k == Kind.NEMESIS ? Kind.RIVAL : k);
            case SWORN -> Optional.of(switch (k) {
                case NEMESIS -> Kind.RIVAL;
                case COUPLE, MENTOR, APPRENTICE -> k;
                default -> Kind.SWORN;
            });
            case COLD -> Optional.of(k == Kind.RIVAL || k == Kind.NEMESIS ? Kind.NEMESIS : Kind.RIVAL);
        };
    }

    private static void mark(Map<Integer, Effect> effects, PersonId p, Effect fx) {
        effects.merge(p.v(), fx, (a, b) -> a.compareTo(b) >= 0 ? a : b);
    }

    private static Optional<PersonId> ruler(StoryWorld w, HouseId h) {
        return w.ruler(h).map(Person::id).filter(p -> playable(w, p));
    }

    /** A living figure of a house no player keeps. */
    private static boolean playable(StoryWorld w, PersonId p) {
        Optional<House> h = w.houseOf(p).map(w.ix::house);
        return w.alive(p) && h.isPresent() && !h.get().player();
    }
}
