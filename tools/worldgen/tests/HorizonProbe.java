package com.cybersicilian.exile_core.progress.client;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

class HorizonProbe {
    public static void main(String[] args) {
        var reads = new AtomicInteger();
        var surface = new HorizonCover();
        int[] edges = surface.sweep(0, 0, 0, 112, 2048, 0, HorizonCover.closed(), (x, z) -> {
            reads.incrementAndGet();
            return x != 0 || z != 144;
        });
        check(edges[0] == HorizonCover.CLOSED, "first missing band closes south");
        check(reads.get() <= 24, "read budget");
        check(HorizonCover.facing(edges, 0, 0) == HorizonCover.CLOSED, "facing closed sector");
        check(edges[HorizonCover.sector(180)] == 2048, "other sectors remain open");

        surface = new HorizonCover();
        edges = surface.sweep(0, 0, 0, 112, 2048, 0, null,
                (x, z) -> x != 0 || z != 208);
        check(edges[0] == 160, "later missing band ends fog short of gap");
        check(HorizonCover.facing(edges, 24, 24) == 160, "facing includes neighbouring sector");

        surface = new HorizonCover();
        edges = surface.sweep(0, 0, 0, 112, 2048, 0, null, (x, z) -> true);
        check(Arrays.stream(edges).allMatch(edge -> edge == 2048), "present terrain is open");
        edges = new HorizonCover().sweep(-5000, 1600, 45, 112, 2048, 0, null, (x, z) -> null);
        check(Arrays.stream(edges).allMatch(edge -> edge == 2048), "unknown terrain does not close");

        int[] previous = HorizonCover.closed();
        edges = new HorizonCover().sweep(0, 0, 0, 112, 144, 0, previous, (x, z) -> true);
        check(Arrays.stream(edges).allMatch(edge -> edge == HorizonCover.CLOSED), "unread sectors retain prior edges");
        reads.set(0);
        edges = new HorizonCover().sweep(0, 0, 0, 112, 2048, 0, previous, (x, z) -> {
            reads.incrementAndGet();
            return null;
        });
        check(reads.get() <= 24, "unknown reads respect budget");
        check(edges[HorizonCover.sector(180)] == 2048, "sampled unknown does not close");
        // With enough budget for the entire first ring, all sectors receive an answer.
        check(Arrays.stream(edges).allMatch(edge -> edge == 2048), "sampled unknown replaces prior edges");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
