package com.cybersicilian.exile.rules.hints;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * One player's hints waiting to be shown. The action bar holds one line at a time, so hints come out one by one,
 * each no sooner than its own delay and at least {@code gap} ticks after the last one shown.
 */
public final class HintQueue {
    private record Pending(Hint hint, long due) {
    }

    private final List<Pending> pending = new ArrayList<>();
    private long lastShown = Long.MIN_VALUE / 2;

    /** Queues a hint fired at {@code now}; a hint already waiting is not queued twice. */
    public void offer(Hint hint, long now) {
        for (Pending p : pending) if (p.hint().id().equals(hint.id())) return;
        pending.add(new Pending(hint, now + hint.delay()));
    }

    /** Withdraw pending ids without counting a display or advancing the gap. They may be offered again. */
    public void discardIf(Predicate<String> expired) {
        pending.removeIf(p -> expired.test(p.hint().id()));
    }

    public boolean isEmpty() { return pending.isEmpty(); }

    /** The next hint to show at {@code now}, removed from the queue, or null if none is due yet. */
    public Hint poll(long now, int gap) {
        if (pending.isEmpty() || now - lastShown < gap) return null;
        Pending best = null;
        for (Pending p : pending) {
            if (p.due() > now) continue;
            if (best == null || p.due() < best.due()
                    || (p.due() == best.due() && p.hint().order() < best.hint().order())) best = p;
        }
        if (best == null) return null;
        pending.remove(best);
        lastShown = now;
        return best.hint();
    }
}
