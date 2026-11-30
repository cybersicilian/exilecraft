package com.cybersicilian.exile_command.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * Numbered groups of units, as in any RTS: Ctrl and a digit stores the selection, the digit recalls it, and
 * recalling the same group twice in quick succession means "show me them" (the view turns to the group).
 * Ids are entity ids; units that have gone are dropped on recall.
 */
public final class ControlGroups {
    /** Two recalls of one group closer than this turn the view to it. */
    public static final long DOUBLE_TAP_MS = 350;

    private final Map<Integer, List<Integer>> groups = new HashMap<>();
    private int lastGroup = -1;
    private long lastAt;

    public void assign(int group, Collection<Integer> ids) {
        if (ids.isEmpty()) groups.remove(group);
        else groups.put(group, List.copyOf(ids));
    }

    /** The group's units still {@code present}; the stored group forgets the rest. */
    public List<Integer> get(int group, IntPredicate present) {
        List<Integer> kept = new ArrayList<>();
        for (int id : groups.getOrDefault(group, List.of())) if (present.test(id)) kept.add(id);
        assign(group, kept);
        return kept;
    }

    /** Records a recall at {@code now}; true when it repeats the last one quickly (turn the view to it). */
    public boolean recall(int group, long now) {
        boolean repeat = group == lastGroup && now - lastAt <= DOUBLE_TAP_MS;
        lastGroup = group;
        lastAt = now;
        return repeat;
    }

    public boolean has(int group) {
        return groups.containsKey(group);
    }
}
