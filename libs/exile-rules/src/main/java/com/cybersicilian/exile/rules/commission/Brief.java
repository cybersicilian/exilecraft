package com.cybersicilian.exile.rules.commission;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * A building brief judged from a record of a room, not the room itself (#459: builders' commissions judged from a
 * survey photo). General: any "build a room like this" goal can use it.
 *
 * @param room      the room type wanted ("kitchen"), or "any"
 * @param furniture at least this many of each furniture category
 * @param work      work block ids it must hold
 */
public record Brief(String room, double minScore, int windows, int light, Map<String, Integer> furniture,
                    List<String> work) {
    public static final String ANY = "any";

    public Brief {
        furniture = Map.copyOf(furniture);
        work = List.copyOf(work);
    }

    /** What was recorded of a room: its type, home score and the counts a brief can ask for. */
    public record Room(String type, double score, int windows, int light, Map<String, Integer> furniture,
                       Set<String> work) {
        public Room {
            furniture = Map.copyOf(furniture);
            work = Set.copyOf(work);
        }
    }

    /** One way a room falls short of a brief. */
    public sealed interface Shortfall {
        record WrongRoom(String wanted) implements Shortfall {}
        record LowScore(double wanted, double had) implements Shortfall {}
        record FewWindows(int wanted) implements Shortfall {}
        record TooDark(int wanted) implements Shortfall {}
        record LacksFurniture(String category, int wanted) implements Shortfall {}
        record LacksWork(String block) implements Shortfall {}
    }

    /** Every shortfall, in the brief's own order (room, score, windows, light, furniture by name, work); empty if met. */
    public List<Shortfall> shortfalls(Room r) {
        List<Shortfall> out = new ArrayList<>();
        if (!room.equals(ANY) && !room.equals(r.type())) out.add(new Shortfall.WrongRoom(room));
        if (r.score() < minScore) out.add(new Shortfall.LowScore(minScore, r.score()));
        if (r.windows() < windows) out.add(new Shortfall.FewWindows(windows));
        if (r.light() < light) out.add(new Shortfall.TooDark(light));
        new TreeMap<>(furniture).forEach((category, n) -> {
            if (r.furniture().getOrDefault(category, 0) < n) out.add(new Shortfall.LacksFurniture(category, n));
        });
        for (String block : work) if (!r.work().contains(block)) out.add(new Shortfall.LacksWork(block));
        return out;
    }
}
