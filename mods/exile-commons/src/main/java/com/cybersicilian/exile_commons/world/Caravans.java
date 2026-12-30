package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Transport;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The economy database's caravans on the move (#2212, docs/townsfolk-and-merchants.md § Caravans): its
 * {@code econ_caravan} rows, read with the towns each round of {@link EconomyLink}, their times turned onto the game's
 * clock. Each travels one of our town links ({@link #link}), so the roads' glue (Legends {@code roads/CaravanRoads})
 * can put a carter on the road where its progress puts it when a player is near. What players take from one (a
 * robbery, a kill, a sale off the cart) is {@link #lost} and goes back with the next round ({@code econ_lose}).
 * Empty while the link is down: the towns then trade by Commons' own haul, which has no caravans.
 */
public final class Caravans {
    /**
     * One caravan on the move: its row id, the towns it goes between (Commons settlement ids), the good and units it
     * carries, and when it left and arrives, in the overworld's day time.
     */
    public record Caravan(long id, UUID from, UUID to, String good, double cargo, long leftAt, long arrives) {
        /** Share of the road behind it at {@code now} (overworld day time), 0 to 1. */
        public double progress(long now) {
            if (arrives <= leftAt) return 1;
            return Math.max(0, Math.min(1, (now - leftAt) / (double) (arrives - leftAt)));
        }

        public boolean onTheRoad(long now) {
            return now >= leftAt && now < arrives;
        }
    }

    /** Last reported cargo still travelling, in game time. Stock is credited only by the economy on arrival. */
    public record Traffic(boolean linked, List<Caravan> loads) {
        public Traffic { loads = List.copyOf(loads); }

        public Map<String, Integer> inboundTenths(UUID town) {
            Map<String, Double> totals = new HashMap<>();
            for (var c : loads) if (town.equals(c.to())) totals.merge(c.good(), c.cargo(), Double::sum);
            Map<String, Integer> tenths = new TreeMap<>();
            totals.forEach((id, n) -> tenths.put(id, (int) Math.floor(n * 10 + 1e-6)));
            return Map.copyOf(tenths);
        }
    }

    public static Traffic traffic(long tick) {
        return traffic(System.currentTimeMillis() / 1000, tick, observed, moving);
    }

    static Traffic traffic(long now, long tick, long lastRead, List<Caravan> moving) {
        // The link reads every 600 ticks. Allow one missed round, then stop advertising the last cargo.
        boolean linked = lastRead > 0 && now >= lastRead && now - lastRead <= 65;
        if (!linked) return new Traffic(false, List.of());
        return new Traffic(true, moving.stream().filter(c -> c.onTheRoad(tick)
                && Double.isFinite(c.cargo()) && c.cargo() > 0).toList());
    }

    private static volatile long observed;
    private static volatile List<Caravan> moving = List.of();
    /** Units lost on the road since the last round, by caravan id (server thread in, the link's thread out). */
    private static final Map<Long, Double> LOST = new ConcurrentHashMap<>();

    private Caravans() {
    }

    /** The caravans on the move at the last read. */
    public static List<Caravan> moving() {
        return moving;
    }

    public static Optional<Caravan> find(long id) {
        return moving.stream().filter(c -> c.id() == id).findFirst();
    }

    /** The town link a caravan travels, either way round, while its towns still have one. */
    public static Optional<Transport.Link> link(SettlementData data, Caravan c) {
        for (Transport.Link l : data.links()) {
            if (l.a.equals(c.from()) && l.b.equals(c.to()) || l.a.equals(c.to()) && l.b.equals(c.from())) {
                return Optional.of(l);
            }
        }
        return Optional.empty();
    }

    /** Units of a caravan's cargo lost on the road; the database takes them off its load at the next round. */
    public static void lost(long id, double units) {
        if (units > 0) LOST.merge(id, units, Double::sum);
    }

    /**
     * Takes the round's {@code econ_caravan} rows (the link's thread). {@code offset} is the database's time less the
     * game's ({@code econ_world.time} against the time sent): a world that ran on while the game was off is ahead.
     */
    static void read(List<Map<String, Object>> rows, long offset) {
        List<Caravan> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            if (Boolean.TRUE.equals(r.get("arrived"))) continue;
            try {
                out.add(new Caravan(EconomySync.num(r.get("id")).longValue(), EconomySync.id(r.get("from_town")),
                        EconomySync.id(r.get("to_town")), String.valueOf(r.get("good")),
                        EconomySync.num(r.get("cargo")).doubleValue(),
                        EconomySync.num(r.get("left_at")).longValue() - offset,
                        EconomySync.num(r.get("arrives")).longValue() - offset));
            } catch (IllegalArgumentException ex) {
                ExileCommons.LOG.debug("Economy link: caravan row not read: {}", ex.getMessage());
            }
        }
        moving = List.copyOf(out);
        observed = System.currentTimeMillis() / 1000;
    }

    /** A failed or disabled economy link must not keep old cargo moving on the public map. */
    static long lastRead() {
        return observed;
    }

    /** Sends what was lost since the last round (the link's thread); a loss not sent stays for the next. */
    static void send(SpacetimeLink l, String world) throws IOException {
        for (Long id : List.copyOf(LOST.keySet())) {
            Double units = LOST.remove(id);
            if (units == null) continue;
            String refused;
            try {
                refused = l.call("econ_lose", List.of(world, id, units)).refusal();
            } catch (IOException ex) {
                lost(id, units);
                throw ex;
            }
            if (!refused.isEmpty()) ExileCommons.LOG.debug("Economy link: caravan {} loss refused: {}", id, refused);
        }
    }

    /** The server stopped: nothing on the move, nothing owed. */
    static void clear() {
        observed = 0;
        moving = List.of();
        LOST.clear();
    }
}
