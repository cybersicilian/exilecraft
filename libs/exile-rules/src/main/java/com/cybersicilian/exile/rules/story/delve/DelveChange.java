package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What changed between two plans of one site's delve (#2328): the live world turn keeps writing sites after their
 * chunks generated, so a built place is brought to its new delve in place instead of being built again. Rooms are
 * matched by kind in the order the plan made them (the first burial room before is the first after), so a room that
 * only gained a grave is the same room.
 *
 * <ul>
 *   <li>{@link Kind#RAISED}: there was no delve before. A standing place fell: its shell is the town that stood
 *   there, and every room is new.</li>
 *   <li>{@link Kind#GREW}: rooms or contents were added and nothing was taken away. Only {@link #rooms} and
 *   {@link #contents} need laying; the rest of the place is left as the players know it.</li>
 *   <li>{@link Kind#REMADE}: the shell changed, or something the old plan held is gone. The place can't be brought
 *   over piece by piece and is laid again from the new plan.</li>
 *   <li>{@link Kind#NONE}: the two plans hold the same things.</li>
 * </ul>
 *
 * A story room's telling and a threshold's scar are replaced, not added to: the newer one counts as added and the
 * older one is not missed.
 *
 * @param rooms    rooms the new plan has that the old had no match for (ids in the new plan)
 * @param contents things added to rooms the old plan already had
 */
public record DelveChange(Kind kind, List<Room> rooms, List<Added> contents) {
    public DelveChange {
        rooms = List.copyOf(rooms);
        contents = List.copyOf(contents);
    }

    public enum Kind { NONE, RAISED, GREW, REMADE }

    /** One thing added to a room both plans have: the room's id in the old plan and in the new, and the thing. */
    public record Added(int oldRoom, int room, Content content) {
    }

    /** The change from {@code before} (empty when the site made no delve) to {@code after}. */
    public static DelveChange between(Optional<Delve> before, Delve after) {
        if (before.isEmpty()) return new DelveChange(Kind.RAISED, after.rooms(), List.of());
        Delve old = before.get();
        if (old.shell() != after.shell()) return new DelveChange(Kind.REMADE, after.rooms(), List.of());
        Map<Room.Kind, List<Room>> was = byKind(old), is = byKind(after);
        List<Room> rooms = new ArrayList<>();
        List<Added> contents = new ArrayList<>();
        for (Room.Kind k : Room.Kind.values()) {
            List<Room> a = was.getOrDefault(k, List.of()), b = is.getOrDefault(k, List.of());
            if (b.size() < a.size()) return new DelveChange(Kind.REMADE, after.rooms(), List.of());
            for (int i = 0; i < b.size(); i++) {
                if (i >= a.size()) {
                    rooms.add(b.get(i));
                    continue;
                }
                List<Content> left = new ArrayList<>(a.get(i).contents());
                for (Content c : b.get(i).contents()) {
                    if (left.remove(c)) continue;
                    left.removeIf(o -> replaces(c, o));
                    contents.add(new Added(a.get(i).id(), b.get(i).id(), c));
                }
                if (!left.isEmpty()) return new DelveChange(Kind.REMADE, after.rooms(), List.of());
            }
        }
        return new DelveChange(rooms.isEmpty() && contents.isEmpty() ? Kind.NONE : Kind.GREW, rooms, contents);
    }

    /** A newer telling stands where the older one did, and a newer scar over the older. */
    private static boolean replaces(Content now, Content old) {
        return now instanceof Content.Telling && old instanceof Content.Telling
                || now instanceof Content.Scar && old instanceof Content.Scar;
    }

    private static Map<Room.Kind, List<Room>> byKind(Delve d) {
        Map<Room.Kind, List<Room>> out = new EnumMap<>(Room.Kind.class);
        for (Room r : d.rooms()) out.computeIfAbsent(r.kind(), k -> new ArrayList<>()).add(r);
        return out;
    }

    /**
     * Whether a built place may be changed now: never while a player is inside its bounds. A place not yet built
     * needs no change at all; it is built from the new plan when its time comes.
     */
    public static boolean mayLay(boolean built, boolean playerInside) {
        return built && !playerInside;
    }
}
