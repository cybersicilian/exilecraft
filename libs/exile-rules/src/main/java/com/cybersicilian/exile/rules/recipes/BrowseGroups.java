package com.cybersicilian.exile.rules.recipes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Append-only catalogue projection. A group takes its first member's place and opens
 * inline. Original rows remain addressable, including the one pictured on the cover.
 * Pass null as the key for a row that must stay independent.
 */
public final class BrowseGroups<T> {
    private final List<T> covers = new ArrayList<>();
    private final Map<String, Integer> positions = new HashMap<>();
    private final Map<Integer, List<T>> members = new HashMap<>();
    private int open = -1;

    public void add(T row, String key, boolean preferred) {
        if (key == null) {
            covers.add(row);
            return;
        }
        int slot = positions.computeIfAbsent(key, k -> {
            covers.add(row);
            return covers.size() - 1;
        });
        members.computeIfAbsent(slot, k -> new ArrayList<>()).add(row);
        if (preferred) covers.set(slot, row);
    }

    private int extra() { return open < 0 ? 0 : members.get(open).size(); }

    public int size() { return covers.size() + extra(); }

    private int slot(int i) {
        if (open < 0 || i <= open) return i;
        int n = extra();
        return i <= open + n ? -1 : i - n;
    }

    public T get(int i) {
        int s = slot(i);
        return s < 0 ? members.get(open).get(i - open - 1) : covers.get(s);
    }

    public int choices(int i) {
        List<T> group = members.get(slot(i));
        return group == null ? 0 : group.size();
    }

    public boolean expanded(int i) { return open >= 0 && open == i; }

    public void toggle(int i) { toggleAndLocate(i); }

    /** The clicked cover can move by a full palette when an earlier group closes. */
    public int toggleAndLocate(int i) {
        if (choices(i) < 2) return i;
        int cover = slot(i);
        open = expanded(i) ? -1 : cover;
        return cover;
    }
}
