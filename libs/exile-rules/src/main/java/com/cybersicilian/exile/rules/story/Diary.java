package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the storyteller has told one player ({@link Storyteller} reads and writes it; Legends saves it).
 *
 * @param told    events told, by id, so none comes twice
 * @param moved   the last move of each rival's against them
 * @param signed  schemes whose sign they were given, until they strike or end
 * @param open    letters and asks not yet answered
 * @param lastDay the last day an event came, and {@code loudDay} the last day a loud one did ({@link #NEVER}: none)
 */
public record Diary(Set<String> told, Map<PersonId, Move> moved, List<Signed> signed, List<Open> open, long lastDay,
                    long loudDay) {
    public static final long NEVER = Long.MIN_VALUE / 2;

    /** What a rival did, in a season. */
    public record Move(Happening.Kind kind, int turn) {
    }

    /** A sign given in a season, and what the player answered, if they did. */
    public record Signed(Scheme scheme, int turn, Optional<Reply.Does> answer) {
    }

    /** An event waiting for its answer until the end of day {@code by}. */
    public record Open(Happening event, long by) {
    }

    public Diary {
        told = Set.copyOf(told);
        moved = Map.copyOf(moved);
        signed = List.copyOf(signed);
        open = List.copyOf(open);
    }

    public static Diary fresh() {
        return new Diary(Set.of(), Map.of(), List.of(), List.of(), NEVER, NEVER);
    }

    public boolean told(String id) { return told.contains(id); }

    /** Whether a rival has moved this season already. */
    boolean moved(PersonId rival, int turn) { return last(rival).filter(m -> m.turn() == turn).isPresent(); }

    /** Whether a rival's last move was this one, within a year: they do not do it again so soon. */
    boolean stale(PersonId rival, Happening.Kind k, int turn) {
        return last(rival).filter(m -> m.kind() == k && turn - m.turn() < StoryWorld.TURNS_A_YEAR).isPresent();
    }

    private Optional<Move> last(PersonId rival) { return Optional.ofNullable(moved.get(rival)); }

    Optional<Signed> standing(PersonId plotter) {
        return signed.stream().filter(s -> s.scheme().plotter().equals(plotter)).findFirst();
    }

    /** An event comes: told, opened for an answer, and a rival's move or a scheme's sign kept. */
    Diary with(Happening h, int turn, long day, long by) {
        Set<String> t = new HashSet<>(told);
        t.add(h.id());
        Map<PersonId, Move> m = new HashMap<>(moved);
        if (h.kind().from() == Happening.From.RIVAL) {
            h.role(Role.TARGET).ifPresent(r -> m.put(((Ref.PersonRef) r).id(), new Move(h.kind(), turn)));
        }
        List<Signed> s = new ArrayList<>(signed);
        h.scheme().ifPresent(x -> {
            if (h.kind() == Happening.Kind.SIGN) s.add(new Signed(x, turn, Optional.empty()));
            else s.removeIf(k -> k.scheme().id().equals(x.id()));
        });
        List<Open> o = new ArrayList<>(open);
        o.add(new Open(h, by));
        return new Diary(t, m, s, o, day, h.kind().loud() ? day : loudDay);
    }

    /** An event is answered, or let lie: closed, and a sign's answer kept. */
    Diary picked(Happening h, Optional<Reply> reply) {
        List<Signed> s = signed.stream().map(k -> reply.isPresent() && signOf(h, k)
                ? new Signed(k.scheme(), k.turn(), reply.map(Reply::does)) : k).toList();
        return new Diary(told, moved, s, open.stream().filter(x -> !x.event().id().equals(h.id())).toList(), lastDay,
                loudDay);
    }

    /** A reply is carried out: one that ends its scheme drops it. */
    Diary landed(Happening h, Reply reply) {
        if (!reply.does().ends()) return this;
        return keeping(signed.stream().filter(k -> !signOf(h, k)).toList(), open);
    }

    private static boolean signOf(Happening h, Signed k) {
        return h.kind() == Happening.Kind.SIGN && h.scheme().filter(x -> x.id().equals(k.scheme().id())).isPresent();
    }

    Diary keeping(List<Signed> s, List<Open> o) {
        return new Diary(told, moved, s, o, lastDay, loudDay);
    }
}
