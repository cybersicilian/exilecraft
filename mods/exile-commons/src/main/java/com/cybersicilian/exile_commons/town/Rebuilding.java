package com.cybersicilian.exile_commons.town;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * How a hub makes bedrooms (#469): its builder first mends a derelict house, then builds a kit house on an open
 * plot. Pure rule, no Minecraft types: sites are opaque packed positions the world glue understands. A finished job
 * raises {@code freeBedrooms}; the glue drains {@link #pending} and places the blocks (via a registered
 * {@link HouseBuilder}, a few per tick), then the room scanner rescans. With no kit registered, only repairs run.
 */
public final class Rebuilding {
    /** Which job a site is. */
    public enum Kind { REPAIR, BUILD }

    /** A finished job for the glue to put into blocks. */
    public record Job(Kind kind, long site) {}

    /** Wilderness registers its house kit here; Commons never depends on it. */
    public interface HouseBuilder {
        /** Place a few blocks of the house at {@code site}; return true once it is whole. */
        boolean place(Kind kind, long site, int blocks);
    }

    /** Stock and days: a repair is cheap and quick, a new house dearer and slower. */
    public static final Map<Kind, Map<String, Double>> COST = Map.of(
            Kind.REPAIR, Map.of("timber", 8.0, "stone", 4.0),
            Kind.BUILD, Map.of("timber", 24.0, "stone", 12.0));
    public static final Map<Kind, Integer> DAYS = Map.of(Kind.REPAIR, 3, Kind.BUILD, 7);

    /** Set by the Wilderness kit; null means repairs only. */
    public static volatile HouseBuilder kit;

    public final Deque<Long> derelicts = new ArrayDeque<>();
    public final Deque<Long> plots = new ArrayDeque<>();
    /** Finished jobs awaiting their blocks. */
    public final List<Job> pending = new ArrayList<>();
    /** Supplied from charter membership at dawn, never persisted across membership changes. */
    public boolean freeRepair;
    private Kind current;
    private long site;
    private int daysLeft;

    /** The next job and its site, repairs before plots; empty when nothing is left to do. */
    public Optional<Kind> next() {
        if (!derelicts.isEmpty()) return Optional.of(Kind.REPAIR);
        if (!plots.isEmpty() && kit != null) return Optional.of(Kind.BUILD);
        return Optional.empty();
    }

    /** One day of work by the town's builder; true when a house finished today. */
    public boolean workDay(Settlement town) {
        if (town.people.stream().noneMatch(p -> "builder".equals(p.profession))) return false;
        if (current == null) {
            Optional<Kind> kind = next();
            if (kind.isEmpty()) return false;
            Map<String, Double> cost = freeRepair && kind.get()==Kind.REPAIR ? Map.of() : COST.get(kind.get());
            for (var e : cost.entrySet()) {
                if (town.market.stock(e.getKey()) < e.getValue()) return false;
            }
            cost.forEach((good, n) -> town.market.addStock(good, -n));
            current = kind.get();
            site = (current == Kind.REPAIR ? derelicts : plots).poll();
            daysLeft = DAYS.get(current);
        }
        if (--daysLeft > 0) return false;
        pending.add(new Job(current, site));
        town.freeBedrooms++;
        current = null;
        return true;
    }

    /** In-progress job as {kind ordinal, site, daysLeft}, or empty when idle (for the save). */
    public long[] progress() {
        return current == null ? new long[0] : new long[] {current.ordinal(), site, daysLeft};
    }

    /** Restore {@link #progress()} from a save. */
    public void restore(long[] p) {
        if (p.length != 3 || p[0] < 0 || p[0] >= Kind.values().length) return;
        current = Kind.values()[(int) p[0]];
        site = p[1];
        daysLeft = (int) p[2];
    }
}
