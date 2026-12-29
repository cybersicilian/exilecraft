package com.cybersicilian.exile_core.company.client;

/** One edit in flight per trade screen. Only an explicit response to our edit releases the next one. */
final class OfferQueue<T> {
    record Edit<T>(int slot, T snapshot) {}
    private Edit<T> sent, desired;

    int selected(int confirmed) { return desired == null ? confirmed : desired.slot(); }
    boolean pending() { return sent != null; }

    boolean select(int slot, T snapshot) {
        desired = new Edit<>(slot, snapshot);
        if (pending()) return false;
        sent = desired;
        return true;
    }

    /** A changed revision can retry an offer, never an acceptance. Rejected slots are not retried. */
    Edit<T> reply(int confirmed, boolean stale, java.util.function.Predicate<Edit<T>> stillValid) {
        if (!pending()) return null;
        var next = desired;
        boolean changed = sent != desired;
        sent = desired = null;
        if ((!changed && !stale) || next.slot() == confirmed || !stillValid.test(next)) return null;
        sent = desired = next;
        return next;
    }
}
