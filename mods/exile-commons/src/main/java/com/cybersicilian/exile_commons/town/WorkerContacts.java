package com.cybersicilian.exile_commons.town;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiFunction;

/** A read-only view of existing relationships and the public thought on the town board.
 * The relationship is the resident's role, so an apprentice holds APPRENTICE towards their teacher.
 * An absent provider, an unknown person and an ordinary acquaintance all work without special rules. */
public record WorkerContacts(Map<UUID, Tie> ties, String message, String detail, boolean warning) {
    public enum Tie { NEIGHBOUR, FRIEND, RIVAL, COUPLE, MENTOR, APPRENTICE }

    public static final WorkerContacts NONE = new WorkerContacts(Map.of(), "", "", false);
    private static volatile BiFunction<Settlement, Townsperson, WorkerContacts> reader = (s, p) -> NONE;

    public WorkerContacts {
        ties = Map.copyOf(ties);
        detail = Objects.requireNonNullElse(detail, "");
        if (message.length() > 96 || !message.matches("[a-z0-9_.-]*")) message = "";
        if (detail.length() > 96) detail = detail.substring(0, 94) + "…";
    }

    public static void register(BiFunction<Settlement, Townsperson, WorkerContacts> source) {
        reader = Objects.requireNonNull(source);
    }

    public static WorkerContacts of(Settlement town, Townsperson resident) {
        return reader.apply(town, resident);
    }

    public Tie tie(UUID person) { return person == null ? Tie.NEIGHBOUR : ties.getOrDefault(person, Tie.NEIGHBOUR); }

    /** A familiar face wins ties. Distance breaks the remaining ties in the world. */
    public int preference(UUID candidate, UUID last) {
        int rank = switch (tie(candidate)) {
            case RIVAL -> -1;
            case APPRENTICE, MENTOR -> 3;
            case COUPLE, FRIEND -> 2;
            case NEIGHBOUR -> 1;
        };
        return rank < 0 ? -1 : 2 * rank + (candidate.equals(last) ? 1 : 0);
    }
}
