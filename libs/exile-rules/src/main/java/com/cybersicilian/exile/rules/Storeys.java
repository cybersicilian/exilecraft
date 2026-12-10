package com.cybersicilian.exile.rules;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * A house's storeys, from how much floor lies at each height (in half blocks, {@link RoomFloors}). The greatest floors
 * are storeys of their own when they lie a storey apart; every other floor is a part level of the one it goes with: a
 * loft or a platform of the storey below it, a sunken floor of the storey above.
 *
 * @param mains each storey's own height, the lowest first
 */
public record Storeys(int[] mains) {
    /** Floors this far apart, in half blocks, are on two storeys: two blocks to stand in and one to stand on. */
    public static final int APART = 6;
    /** Less floor than this at a height is a ledge, not a storey. */
    static final int LEAST = 4;

    public static Storeys of(Map<Integer, Integer> area) {
        List<Map.Entry<Integer, Integer>> most = area.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<Integer, Integer> e) -> -e.getValue()).thenComparing(Map.Entry::getKey)).toList();
        TreeSet<Integer> mains = new TreeSet<>();
        for (Map.Entry<Integer, Integer> e : most) {
            int h = e.getKey();
            if (!mains.isEmpty() && (e.getValue() < LEAST || mains.stream().anyMatch(m -> Math.abs(m - h) < APART))) continue;
            mains.add(h);
        }
        return new Storeys(mains.isEmpty() ? new int[] {0} : mains.stream().mapToInt(Integer::intValue).toArray());
    }

    public int count() { return mains.length; }

    /** The storey a floor at this height belongs to. */
    public int at(int height) {
        int below = 0;
        while (below + 1 < mains.length && mains[below + 1] <= height) below++;
        if (below + 1 >= mains.length || height < mains[below]) return below;
        int up = mains[below + 1] - height, down = height - mains[below];
        return up < down && down >= APART ? below + 1 : below;
    }

    /** How far over (or under) its storey's own floor a height lies, in half blocks. */
    public int offset(int height) { return height - mains[at(height)]; }

    @Override public boolean equals(Object o) { return o instanceof Storeys s && Arrays.equals(mains, s.mains); }

    @Override public int hashCode() { return Arrays.hashCode(mains); }
}
