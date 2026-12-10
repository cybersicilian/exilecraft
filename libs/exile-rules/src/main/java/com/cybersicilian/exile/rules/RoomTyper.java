package com.cybersicilian.exile.rules;

import java.util.Map;

/**
 * Names what a room is for (bedroom, kitchen, workshop...). Exile Commons owns the room types and their rules, and
 * the judge for close calls; it installs its typer in Exile Core ({@code ExileServices.installRoomTyper}) so houses,
 * towns and Frontier all use one. Without Commons, {@link #HINTS} reads the furniture table's room hints.
 */
public interface RoomTyper {
    /**
     * @param source "rules", "judge", "pending" (a judge answer is on its way; the rules' guess stands meanwhile) or "plan"
     *               (the structure's plan names the room, Core's {@code RoomPlans})
     */
    record Typed(String type, String source) {
        public static final Typed UNKNOWN = new Typed("unknown", "rules");
    }

    /**
     * @param lastChangeMs when the room's blocks last changed (the judge waits for a room to settle)
     * @param dimension    the room's dimension id, for pictures
     * @param bounds       inclusive {minX, minY, minZ, maxX, maxY, maxZ}, for pictures; null for none
     */
    Typed type(RoomSummary room, long lastChangeMs, String dimension, int[] bounds);

    /** A player disputes a room's type: one more judge call, once per room change. False when it can't. */
    default boolean contest(RoomSummary room, String dimension, int[] bounds) { return false; }

    /**
     * One thing a type asks of a room, and whether this room has it.
     *
     * @param need a translation key naming it ("a stove or smoker")
     */
    record Check(String need, boolean done) {}

    /**
     * How near a room is to being a type, by the rules: its score, and the checklist of what the type asks.
     *
     * @param close whether it scores near enough the room's own type to split its use (a mixed room)
     */
    record Progress(String type, double score, boolean close, java.util.List<Check> checks) {
        public Progress { checks = java.util.List.copyOf(checks); }

        public long done() { return checks.stream().filter(Check::done).count(); }
    }

    /**
     * The types a room is nearest to besides its own, nearest first, at most {@code limit}: what an untyped room could
     * become and what it lacks, or what a typed room also reads as. Rules only, never the judge.
     */
    default java.util.List<Progress> progress(RoomSummary room, String type, int limit) { return java.util.List.of(); }

    /** The most common room hint of the room's furniture, ignoring "any". */
    RoomTyper HINTS = (room, changed, dim, bounds) -> room.hints().entrySet().stream()
            .filter(e -> !e.getKey().equals("any") && !e.getKey().isBlank())
            .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
            .map(e -> new Typed(e.getKey(), "rules")).orElse(Typed.UNKNOWN);
}
