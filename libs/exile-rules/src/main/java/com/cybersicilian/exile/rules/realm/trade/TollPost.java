package com.cybersicilian.exile.rules.realm.trade;

import java.util.List;
import java.util.Objects;

/**
 * A toll post on a road where it crosses from one realm into another (docs/realms.md R3, #1914; Ian's card,
 * 2026-12-02: players' carts and packs pay at a post on the road at the same share as towns, and may go round it).
 * What a load owes at a share of its price ({@link TradeLaw#toll}), where on a road the post stands, and which way a
 * traveller passes its boom. Pure: no Minecraft types; the world glue reads lands and prices and moves the coin.
 */
public final class TollPost {
    /** Blocks the boom reaches either side of the road's middle: five blocks span a three-wide road on a bend. */
    public static final int HALF_BOOM = 2;
    /** How far along the road from the boom a traveller is "at" it: walking up to it pays, or lifts it for free. */
    public static final double REACH = 1.6;
    /** Ticks a paid toll lets its payer through without paying again (30 s: time to cross and come back for a cart). */
    public static final int PASS_TICKS = 600;
    /** Ticks the boom stays up after the last traveller it was lifted for has gone through. */
    public static final int OPEN_TICKS = 40;
    /** Blocks either side of the road a post watches for travellers going round it (#1939). */
    public static final int GO_ROUND_REACH = 48;
    /** Blocks along the road either side of the boom a post keeps watch over a traveller's side. */
    public static final int WATCH_ALONG = 16;
    /** The most a traveller moves along the road between two looks and still counts as crossing, not teleporting. */
    public static final double MAX_STEP = 12;
    /**
     * Share of a load's worth that going round on a shut road counts as (permille): a shut road is heavier than any
     * toll the law asks, so a crossing there weighs more than a dodged toll.
     */
    public static final int SHUT_PERMILLE = 500;

    private TollPost() {
    }

    /** One good in a load: how many units and the price of one where the load is going (copper). */
    public record Line(int units, long price) {
        public Line {
            if (units < 0 || price < 0) throw new IllegalArgumentException("a load can't hold less than nothing");
        }
    }

    /** What a load owes at {@code permille} of its price, in thousandths of a copper. */
    public static long dueMilli(Iterable<Line> load, int permille) {
        if (permille < 0 || permille > 1000) throw new IllegalArgumentException("a toll is 0 to 1000 permille");
        long milli = 0;
        for (Line l : load) milli += l.units() * l.price() * permille;
        return milli;
    }

    /** What a load owes at {@code permille} of its price, in whole coppers: rounded up, so any tolled load pays one. */
    public static long due(Iterable<Line> load, int permille) {
        return Math.ceilDiv(dueMilli(load, permille), 1000);
    }

    /**
     * Where a road crosses from one realm into another, as the index {@code i} of the first point past the crossing
     * (the post stands between points {@code i - 1} and {@code i}), or -1 when the road stays in one realm.
     * {@code realms} is the realm at each of the road's points in walking order, null where no realm holds the land:
     * a stretch no realm holds counts as the realm before it, so a road from one realm over open land into another
     * crosses where the second begins. Of several crossings, the one nearest the road's middle.
     */
    public static int crossing(List<String> realms) {
        Objects.requireNonNull(realms);
        int n = realms.size();
        String last = null;
        int first = -1;
        for (int i = 0; i < n && first < 0; i++) if (realms.get(i) != null) first = i;
        if (first < 0) return -1;
        last = realms.get(first);
        int best = -1;
        for (int i = first + 1; i < n; i++) {
            String r = realms.get(i);
            if (r == null || r.equals(last)) continue;
            if (best < 0 || Math.abs(2 * i - n) < Math.abs(2 * best - n)) best = i;
            last = r;
        }
        return best;
    }

    /**
     * The road's direction from one point to the next, snapped to the block axis it runs nearest: {@code {1, 0}},
     * {@code {-1, 0}}, {@code {0, 1}} or {@code {0, -1}}. A road going nowhere runs along x.
     */
    public static int[] axis(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) return new int[] {dx < 0 ? -1 : 1, 0};
        return new int[] {0, dz < 0 ? -1 : 1};
    }

    /**
     * Which way a traveller at {@code (dx, dz)} from the boom's middle passes it, for a road running along
     * {@code (ax, az)} (an {@link #axis}): 1 when they stand behind it and go ahead, -1 when they stand ahead and go
     * back, 0 when they stand level with the boom.
     */
    public static int heading(double dx, double dz, int ax, int az) {
        double along = dx * ax + dz * az;
        return along < 0 ? 1 : along > 0 ? -1 : 0;
    }

    /**
     * Whether a traveller at {@code (dx, dz)} from the boom's middle stands at it: within {@link #REACH} of it along
     * the road and within its span across, for a road along {@code (ax, az)}.
     */
    public static boolean atBoom(double dx, double dz, int ax, int az) {
        double along = Math.abs(dx * ax + dz * az);
        double across = Math.abs(dx * az - dz * ax);
        return along <= REACH && across <= HALF_BOOM + 0.5;
    }

    /** Whether a traveller at {@code (dx, dz)} from the boom's middle is near enough the post to be watched going round. */
    public static boolean watched(double dx, double dz, int ax, int az) {
        double along = Math.abs(dx * ax + dz * az);
        double across = Math.abs(dx * az - dz * ax);
        return along <= WATCH_ALONG && across <= GO_ROUND_REACH;
    }

    /**
     * Which way a traveller crossed the line through the boom between two looks, from how far along the road they
     * stood each time ({@code dx * ax + dz * az}): 0 ahead, 1 back, or -1 when they didn't cross (still on one side,
     * standing level with it, or moved too far at once to have walked it).
     */
    public static int crossed(double alongBefore, double alongAfter) {
        if (Math.abs(alongAfter - alongBefore) > MAX_STEP) return -1;
        if (alongBefore < 0 && alongAfter > 0) return 0;
        if (alongBefore > 0 && alongAfter < 0) return 1;
        return -1;
    }

    /**
     * What going round a post with {@code load} weighs as an offence, in copper: the toll it owed at {@code permille},
     * or on a shut road at least {@link #SHUT_PERMILLE} of its worth. Nothing carried, or a free way open, is nothing.
     */
    public static long dodged(Iterable<Line> load, int permille, boolean shut) {
        return due(load, shut ? Math.max(permille, SHUT_PERMILLE) : permille);
    }
}
