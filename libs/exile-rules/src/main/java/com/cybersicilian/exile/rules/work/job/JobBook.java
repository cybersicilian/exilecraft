package com.cybersicilian.exile.rules.work.job;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * What a town's keeper has said about its jobs (docs/townsfolk-jobs.md), set from the Command Post's town page. The
 * job market still chooses who works what; the book only bounds it:
 * <ul>
 *   <li><b>posts</b>: how many people the town keeps at a trade whatever it pays (a floor, filled by
 *       {@link Staffing});</li>
 *   <li><b>closed</b> trades nobody takes, and whose people are let go;</li>
 *   <li><b>pins</b>: a person kept in one trade;</li>
 *   <li><b>off</b>: tasks (work goal ids) nobody in the town does.</li>
 * </ul>
 * Trades and tasks are ids from data, so the book knows none by name. No Minecraft types.
 */
public final class JobBook {
    /** The most posts one trade can be given. */
    public static final int MAX_POSTS = 64;

    private final Map<String, Integer> posts = new TreeMap<>();
    private final Set<String> closed = new TreeSet<>();
    private final Map<UUID, String> pins = new HashMap<>();
    private int pinVersion;

    /** Identifies the displayed assignment set within a live town. Orders do not survive reconnect. */
    public int pinVersion() { return pinVersion; }
    private final Set<String> off = new TreeSet<>();

    /** The posts the town keeps at {@code trade}; 0 when none were set. */
    public int posts(String trade) {
        return posts.getOrDefault(trade, 0);
    }

    /** Sets a trade's posts, within 0 and {@link #MAX_POSTS}; 0 clears them. */
    public void posts(String trade, int wanted) {
        int n = Math.max(0, Math.min(MAX_POSTS, wanted));
        if (n == 0) posts.remove(trade);
        else posts.put(trade, n);
    }

    public Map<String, Integer> posts() {
        return Collections.unmodifiableMap(posts);
    }

    public boolean closed(String trade) {
        return closed.contains(trade);
    }

    /** Closes or opens a trade. Closing one clears its posts: a town can't keep people at a trade nobody may take. */
    public void close(String trade, boolean shut) {
        if (shut) {
            closed.add(trade);
            posts.remove(trade);
        } else closed.remove(trade);
    }

    public Set<String> closed() {
        return Collections.unmodifiableSet(closed);
    }

    /** The trade a person is kept in, if any. */
    public Optional<String> pin(UUID person) {
        return Optional.ofNullable(pins.get(person));
    }

    /** Keeps a person in {@code trade}; null or blank lets them go back to the market. */
    public void pin(UUID person, String trade) {
        String next = trade == null || trade.isBlank() ? null : trade;
        String old = next == null ? pins.remove(person) : pins.put(person, next);
        if (!java.util.Objects.equals(old, next)) pinVersion++;
    }

    public Map<UUID, String> pins() {
        return Collections.unmodifiableMap(pins);
    }

    /** Whether a task (a work goal id) is switched off in this town. */
    public boolean off(String task) {
        return off.contains(task);
    }

    public void off(String task, boolean stopped) {
        if (stopped) off.add(task);
        else off.remove(task);
    }

    public Set<String> off() {
        return Collections.unmodifiableSet(off);
    }

    /** Forgets pins of people no longer in the town, so the book does not grow with everyone who ever lived there. */
    public boolean prune(Set<UUID> living) {
        if (!pins.keySet().retainAll(living)) return false;
        pinVersion++;
        return true;
    }

    /** True when nothing was ever set, so the town's save can leave the book out. */
    public boolean isEmpty() {
        return posts.isEmpty() && closed.isEmpty() && pins.isEmpty() && off.isEmpty();
    }
}
