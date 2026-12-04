package com.cybersicilian.exile.rules;

import java.util.Map;

/**
 * Names what a room is for (bedroom, kitchen, workshop...). Exile Commons owns the room types and their rules, and
 * the judge for close calls; it installs its typer in Exile Core ({@code ExileServices.installRoomTyper}) so houses,
 * towns and Frontier all use one. Without Commons, {@link #HINTS} reads the furniture table's room hints.
 */
public interface RoomTyper {
    /** @param source "rules", "judge" or "pending" (a judge answer is on its way; the rules' guess stands meanwhile) */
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

    /** The most common room hint of the room's furniture, ignoring "any". */
    RoomTyper HINTS = (room, changed, dim, bounds) -> room.hints().entrySet().stream()
            .filter(e -> !e.getKey().equals("any") && !e.getKey().isBlank())
            .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
            .map(e -> new Typed(e.getKey(), "rules")).orElse(Typed.UNKNOWN);
}
