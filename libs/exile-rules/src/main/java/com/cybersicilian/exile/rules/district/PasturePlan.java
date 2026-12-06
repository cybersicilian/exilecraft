package com.cybersicilian.exile.rules.district;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a pasture's herders do for its animals (docs/plans/districts.md § 6, D7, #2449). The pasture holds one head per
 * {@link #CELLS_PER_HEAD} cells. Below that, ready adults of a species are fed in pairs, one pair for each head of room,
 * so they breed; the rest, and every animal once the pasture is full, are fed for the day's milk, eggs and wool.
 * Woolly ones are shorn, fed milkers milked once a day, and heads past the count culled, adults first.
 */
public final class PasturePlan {
    public static final int CELLS_PER_HEAD = 8;

    private PasturePlan() {}

    /** The heads a pasture of {@code cells} holds. */
    public static int capacity(int cells) {
        return Math.max(2, cells / CELLS_PER_HEAD);
    }

    /**
     * One animal: its id, species, whether it is grown, whether it could breed now (grown, not in love, no cooldown),
     * whether it ate today, whether it can be shorn, and whether it gives milk and hasn't been milked today.
     */
    public record Head(int id, String species, boolean adult, boolean ready, boolean fed, boolean woolly, boolean milkable) {}

    public enum Act { BREED, FEED, SHEAR, MILK, CULL }

    public record Task(int id, Act act) {}

    public static List<Task> plan(List<Head> heads, int capacity) {
        List<Task> out = new ArrayList<>();
        List<Head> culled = new ArrayList<>();
        int over = heads.size() - capacity;
        for (int i = 0; i < heads.size() && over > 0; i++) {
            if (heads.get(i).adult()) {
                culled.add(heads.get(i));
                out.add(new Task(heads.get(i).id(), Act.CULL));
                over--;
            }
        }
        for (int i = heads.size() - 1; i >= 0 && over > 0; i--) {
            if (!culled.contains(heads.get(i))) {
                culled.add(heads.get(i));
                out.add(new Task(heads.get(i).id(), Act.CULL));
                over--;
            }
        }
        int room = Math.max(0, capacity - heads.size());
        Map<String, List<Head>> ready = new HashMap<>();
        for (Head h : heads) if (h.ready() && !culled.contains(h)) ready.computeIfAbsent(h.species(), k -> new ArrayList<>()).add(h);
        List<Head> breeding = new ArrayList<>();
        for (List<Head> kind : ready.values()) {
            for (int i = 0; i + 1 < kind.size() && room > 0; i += 2, room--) {
                breeding.add(kind.get(i));
                breeding.add(kind.get(i + 1));
            }
        }
        for (Head h : breeding) out.add(new Task(h.id(), Act.BREED));
        for (Head h : heads) {
            if (culled.contains(h)) continue;
            if (!h.fed() && !breeding.contains(h)) out.add(new Task(h.id(), Act.FEED));
            if (h.woolly()) out.add(new Task(h.id(), Act.SHEAR));
            if (h.milkable() && (h.fed() || breeding.contains(h))) out.add(new Task(h.id(), Act.MILK));
        }
        return out;
    }
}
