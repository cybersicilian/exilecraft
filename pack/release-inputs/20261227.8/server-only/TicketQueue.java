package com.cybersicilian.exile_commons.keeping;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Server-thread only. The ledger tracks intent, including cells still waiting for a full chunk. */
public final class TicketQueue {
    public interface Chunks {
        boolean ready(long cell);
        void stage(long cell, boolean add);
        void keep(UUID owner, long cell, boolean add);
    }

    private record Request(UUID owner, long cell) {}
    private final TicketLedger desired = new TicketLedger();
    private final LinkedHashSet<Request> pending = new LinkedHashSet<>();
    private static final int RETRY_TICKS = 600;
    private int waiting;

    public void record(UUID owner, long cell) {
        desired.record(owner, cell);
    }

    public Set<UUID> owners() {
        return desired.owners();
    }

    public boolean idle() {
        return pending.isEmpty();
    }

    public void reconcile(Chunks chunks, UUID owner, long[] wanted) {
        TicketLedger.Change change = desired.reconcile(owner, wanted);
        for (long cell : change.release()) {
            Request request = new Request(owner, cell);
            if (waiting > 0 && request.equals(pending.getFirst())) unstage(chunks, cell);
            if (!pending.remove(request)) chunks.keep(owner, cell, false);
        }
        for (long cell : change.force()) pending.add(new Request(owner, cell));
    }

    /** Only the head may have a temporary ticket. Never wait on the chunk future in a tick. */
    public void tick(Chunks chunks) {
        if (pending.isEmpty()) return;
        Request head = pending.getFirst();
        if (chunks.ready(head.cell())) {
            chunks.keep(head.owner(), head.cell(), true);
            unstage(chunks, head.cell());
            pending.removeFirst();
        } else if (waiting == 0) {
            chunks.stage(head.cell(), true);
            waiting = RETRY_TICKS;
        } else if (waiting == 1) {
            // A failed load should not starve every other town. Retry at the back.
            unstage(chunks, head.cell());
            pending.addLast(pending.removeFirst());
        } else {
            waiting--;
        }
    }

    private void unstage(Chunks chunks, long cell) {
        if (waiting > 0) {
            chunks.stage(cell, false);
            waiting = 0;
        }
    }
}
