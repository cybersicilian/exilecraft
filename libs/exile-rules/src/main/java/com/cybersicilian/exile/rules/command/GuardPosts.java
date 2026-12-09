package com.cybersicilian.exile.rules.command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Guard posts and their beats (#1923; docs/plans/command-post-rts.md §3, "watch"): spots a commander sets on the walls
 * from the post, saved with the town and not the guard, so a guard who falls leaves the post to the next one drafted.
 * Each post may carry a beat, a patrol walked out from the post and back. Which guard stands which post is worked out
 * here: a guard keeps the post it holds; an empty post takes the nearest free guard; while a wave is coming the posts
 * facing it are filled first. No Minecraft types.
 */
public final class GuardPosts {
    /** Posts one town keeps, and spots one beat may add after its post. */
    public static final int MAX_POSTS = 12, MAX_BEAT = 6;
    /** How far a posted guard sees, and how far from its post it chases a foe (the same as a guard's sight). */
    public static final int SIGHT = 16;
    /** A click this close to a post picks it rather than setting a new one. */
    public static final int PICK = 2;

    private GuardPosts() {
    }

    /** A block position. */
    public record Spot(int x, int y, int z) {
        public long dist2(Spot o) {
            long dx = x - o.x, dy = y - o.y, dz = z - o.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    /** A post and its beat (empty: the guard stands at the post). */
    public record Post(Spot at, List<Spot> beat) {
        public Post {
            beat = List.copyOf(beat.size() > MAX_BEAT ? beat.subList(0, MAX_BEAT) : beat);
        }

        public Post(Spot at) {
            this(at, List.of());
        }

        /** The post, then each spot of its beat: the walk a guard goes out along and back. */
        public List<Spot> walk() {
            List<Spot> out = new ArrayList<>(beat.size() + 1);
            out.add(at);
            out.addAll(beat);
            return out;
        }

        /** This post with {@code s} added to the end of its beat; unchanged once the beat is full. */
        public Post extend(Spot s) {
            if (beat.size() >= MAX_BEAT) return this;
            List<Spot> b = new ArrayList<>(beat);
            b.add(s);
            return new Post(at, b);
        }
    }

    /** The index of the post within {@link #PICK} of {@code s} (the nearest), or -1. */
    public static int pick(List<Post> posts, Spot s) {
        int best = -1;
        long bestD = (long) PICK * PICK + 1;
        for (int i = 0; i < posts.size(); i++) {
            long d = posts.get(i).at().dist2(s);
            if (d < bestD) {
                best = i;
                bestD = d;
            }
        }
        return best;
    }

    /**
     * The order posts are filled in: by how far round each lies from {@code strike} (the bearing, radians from east,
     * a coming wave musters on, seen from the town's middle at {@code cx}, {@code cz}), nearest first; in the order they
     * were set when no wave is coming ({@code strike} NaN).
     */
    public static List<Integer> order(List<Post> posts, double cx, double cz, double strike) {
        List<Integer> out = new ArrayList<>(posts.size());
        for (int i = 0; i < posts.size(); i++) out.add(i);
        if (Double.isNaN(strike)) return out;
        out.sort(Comparator.comparingDouble(i -> gap(Math.atan2(posts.get(i).at().z() + 0.5 - cz, posts.get(i).at().x() + 0.5 - cx), strike)));
        return out;
    }

    /** The angle between two bearings, 0 to pi. */
    static double gap(double a, double b) {
        double d = Math.abs(a - b) % (2 * Math.PI);
        return d > Math.PI ? 2 * Math.PI - d : d;
    }

    /**
     * Who stands which post, as post index to guard. {@code guards} are the town's guards and where they stand now;
     * {@code held} is the last assignment. A guard still among {@code guards} keeps the post it held; then each empty
     * post, in {@code order}, takes the nearest guard not yet posted. Guards left over walk the town's usual beat.
     */
    public static Map<Integer, UUID> assign(List<Post> posts, Map<UUID, Spot> guards, Map<Integer, UUID> held, List<Integer> order) {
        Map<Integer, UUID> out = new HashMap<>();
        Set<UUID> posted = new HashSet<>();
        held.forEach((post, guard) -> {
            if (post >= 0 && post < posts.size() && guards.containsKey(guard) && posted.add(guard)) out.put(post, guard);
        });
        for (int post : order) {
            if (post < 0 || post >= posts.size() || out.containsKey(post)) continue;
            Spot at = posts.get(post).at();
            UUID best = null;
            long bestD = Long.MAX_VALUE;
            for (Map.Entry<UUID, Spot> g : guards.entrySet()) {
                if (posted.contains(g.getKey())) continue;
                long d = g.getValue().dist2(at);
                if (d < bestD || d == bestD && best != null && g.getKey().compareTo(best) < 0) {
                    best = g.getKey();
                    bestD = d;
                }
            }
            if (best == null) break;
            out.put(post, best);
            posted.add(best);
        }
        return out;
    }

    /** Posts with nobody on them. */
    public static int unmanned(int posts, Map<Integer, UUID> assigned) {
        int n = 0;
        for (int i = 0; i < posts; i++) if (!assigned.containsKey(i)) n++;
        return n;
    }

    /** The posts after taking post {@code index} up: the assignment's indices past it move down one. */
    public static Map<Integer, UUID> without(Map<Integer, UUID> held, int index) {
        Map<Integer, UUID> out = new HashMap<>();
        held.forEach((post, guard) -> {
            if (post < index) out.put(post, guard);
            else if (post > index) out.put(post - 1, guard);
        });
        return out;
    }
}
