package com.cybersicilian.exile.rules.boss;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A duelist's shown turn order (#731; {@code docs/bosses/aether-side-bosses.md} § Who she fights): the boss challenges
 * one fighter at a time, in turn round the group, never by damage, so the group can't pass her attention around and
 * everyone has to learn her verb. The challenged fighter takes {@link #TURNS_EACH} of her blows, then the challenge
 * passes to the next. Fighters keep the order they joined in; a newcomer joins at the end, and when the challenged
 * one leaves the challenge passes to whoever was next.
 *
 * @param <T> how a fighter is named (a UUID in game)
 */
public final class ChallengeOrder<T> {
    /** Blows each challenged fighter takes before the challenge passes. */
    public static final int TURNS_EACH = 3;

    private final List<T> order = new ArrayList<>();
    private final int turnsEach;
    private int at;
    private int taken;

    public ChallengeOrder() {
        this(TURNS_EACH);
    }

    public ChallengeOrder(int turnsEach) {
        this.turnsEach = Math.max(1, turnsEach);
    }

    /** Brings the order up to who is here now. */
    public void sync(Collection<? extends T> present) {
        T current = current();
        int keptBefore = 0;
        boolean currentKept = false;
        List<T> kept = new ArrayList<>(order.size());
        for (int i = 0; i < order.size(); i++) {
            T t = order.get(i);
            if (!present.contains(t)) continue;
            if (i < at) keptBefore++;
            if (i == at) currentKept = true;
            kept.add(t);
        }
        order.clear();
        order.addAll(kept);
        // Choose among existing fighters before appending newcomers, including when the order wraps.
        int next = kept.isEmpty() ? 0 : keptBefore % kept.size();
        for (T t : present) {
            if (!order.contains(t)) order.add(t);
        }
        if (order.isEmpty()) {
            at = 0;
            taken = 0;
            return;
        }
        at = next;
        if (!currentKept || current == null) taken = 0;
    }

    /** The challenged fighter, or null with nobody here. */
    public T current() {
        return order.isEmpty() ? null : order.get(at);
    }

    /** The fighter {@code n} turns after the challenged one (0 is the challenged one), or null with nobody here. */
    public T after(int n) {
        return order.isEmpty() ? null : order.get(Math.floorMod(at + n, order.size()));
    }

    /** The order from the challenged fighter on, as it is shown. */
    public List<T> upcoming() {
        List<T> out = new ArrayList<>(order.size());
        for (int i = 0; i < order.size(); i++) out.add(after(i));
        return out;
    }

    /** One of her blows went at the challenged fighter; after the last of their turns the challenge passes. */
    public T took() {
        if (order.isEmpty()) return null;
        if (++taken >= turnsEach) return pass();
        return current();
    }

    /** The challenge passes to the next fighter in turn now. */
    public T pass() {
        if (order.isEmpty()) return null;
        at = (at + 1) % order.size();
        taken = 0;
        return current();
    }

    /** Blows the challenged fighter has still to take. */
    public int remaining() {
        return order.isEmpty() ? 0 : turnsEach - taken;
    }

    public int size() {
        return order.size();
    }
}
