package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.Treasury;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Coach fares between towns (#2330; {@code world/Coaches} is the glue). Pure rules: no Minecraft types.
 *
 * <p>A coach goes from a town to every town the roads reach, by the shortest road that is open: a link carries coaches
 * when it {@link #runs} and the realms' law on the roads lets a rider through that way ({@link TownTrade.Terms#open},
 * the same {@link TownTrade#law()} goods and merchants go by), so a war or an embargo drops the road out. The fare is
 * a copper per {@link #BLOCKS_PER_COPPER} blocks of road, at least {@link #LEAST_FARE}. Each tolled crossing on the way
 * adds its toll, reckoned on the fare as on the price of goods ({@link #toll}) and kept by the same treasury as the
 * goods' toll ({@link TownTrade.Terms#keeper}, the town entered); the board shows fare and tolls together
 * ({@link Trip#price}). Tolls don't steer the coach: it takes the shortest open road and its tolls with it.
 */
public final class CoachFares {
    /** Road blocks a copper of fare carries you. */
    public static final int BLOCKS_PER_COPPER = 16;
    /** The least a ride costs. */
    public static final long LEAST_FARE = 8;

    /** A toll paid on the way, and the treasury that keeps it. */
    public record Toll(Treasury keeper, long copper) {
    }

    /**
     * A town the coach reaches: how far by road, the fare, the tolls on the way, and the link it arrives by (whose far
     * end is where the rider steps down).
     */
    public record Trip(UUID town, int blocks, long fare, List<Toll> tolls, Transport.Link last) {
        public Trip {
            tolls = List.copyOf(tolls);
        }

        /** Every toll on the way. */
        public long toll() {
            return tolls.stream().mapToLong(Toll::copper).sum();
        }

        /** What the rider pays in all: the fare and the tolls. */
        public long price() {
            return fare + toll();
        }
    }

    private CoachFares() {
    }

    /**
     * Does a coach run on this link? On a road on the ground end to end: one the towns built ({@code ROAD}, or a
     * {@code TRAIN} line, which keeps its road), or one charted on the road network, a player's included, whatever
     * kind the link is reckoned as (a charted road stays on the ground if the towns later run boats along it). Never
     * a sea lane, nor a link with no route to step down at.
     */
    public static boolean runs(Transport.Link l) {
        if (l.sea || l.route == null) return false;
        return l.charted || l.built == Transport.Kind.ROAD || l.built == Transport.Kind.TRAIN;
    }

    /** The fare for a ride of {@code blocks} blocks of road. */
    public static long fare(int blocks) {
        return Math.max(LEAST_FARE, Math.round(blocks / (double) BLOCKS_PER_COPPER));
    }

    /** The toll a rider owes going through under {@code terms} on a ride of {@code fare} copper; 0 on a shut way. */
    public static long toll(TownTrade.Terms terms, long fare) {
        return terms.open() ? Math.ceilDiv(terms.tollMilli(fare), 1000) : 0;
    }

    /**
     * Every town the coach reaches from {@code from} along {@code links}, nearest first. {@code law} gives the terms
     * for a rider going from one town into the next along a link (asked once a way per call); a shut way is no road.
     */
    public static List<Trip> trips(Collection<Transport.Link> links, UUID from,
                                   BiFunction<UUID, UUID, TownTrade.Terms> law) {
        Map<String, TownTrade.Terms> asked = new HashMap<>();
        Map<UUID, Integer> best = new HashMap<>();
        Map<UUID, Transport.Link> via = new HashMap<>();
        Map<UUID, TownTrade.Terms> through = new HashMap<>();
        PriorityQueue<Map.Entry<UUID, Integer>> open = new PriorityQueue<>(Map.Entry.comparingByValue());
        best.put(from, 0);
        open.add(Map.entry(from, 0));
        while (!open.isEmpty()) {
            Map.Entry<UUID, Integer> e = open.poll();
            UUID here = e.getKey();
            if (e.getValue() > best.getOrDefault(here, Integer.MAX_VALUE)) continue;
            for (Transport.Link l : links) {
                if (!runs(l) || !(l.a.equals(here) || l.b.equals(here))) continue;
                UUID next = l.a.equals(here) ? l.b : l.a;
                int d = e.getValue() + l.length;
                if (d >= best.getOrDefault(next, Integer.MAX_VALUE)) continue;
                TownTrade.Terms terms = asked.computeIfAbsent(here + ">" + next, k -> law.apply(here, next));
                if (!terms.open()) continue;
                best.put(next, d);
                via.put(next, l);
                through.put(next, terms);
                open.add(Map.entry(next, d));
            }
        }
        List<Trip> out = new ArrayList<>();
        best.entrySet().stream().filter(b -> !b.getKey().equals(from)).sorted(Map.Entry.comparingByValue())
                .forEach(b -> out.add(trip(from, b.getKey(), b.getValue(), via, through)));
        return out;
    }

    /** The trip to {@code town}, its tolls read back along the way the coach came. */
    private static Trip trip(UUID from, UUID town, int blocks, Map<UUID, Transport.Link> via,
                             Map<UUID, TownTrade.Terms> through) {
        long fare = fare(blocks);
        List<Toll> tolls = new ArrayList<>();
        for (UUID at = town; !at.equals(from); ) {
            Transport.Link l = via.get(at);
            long toll = toll(through.get(at), fare);
            if (toll > 0) tolls.add(0, new Toll(through.get(at).keeper(), toll));
            at = l.a.equals(at) ? l.b : l.a;
        }
        return new Trip(town, blocks, fare, tolls, via.get(town));
    }
}
