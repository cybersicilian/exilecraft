package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.keeping.TicketQueue;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class TicketQueueTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);
    private record Ticket(UUID owner, long cell) {}
    private final TicketQueue queue = new TicketQueue();
    private final Set<Long> loaded = new HashSet<>();
    private final Set<Ticket> forced = new HashSet<>();
    private Long staging;
    private int additions;
    private final TicketQueue.Chunks chunks = new TicketQueue.Chunks() {
        public boolean ready(long cell) { return loaded.contains(cell); }
        public void stage(long cell, boolean add) {
            if (add) assertNull(staging);
            else assertEquals(cell, staging.longValue());
            staging = add ? cell : null;
        }
        public void keep(UUID owner, long cell, boolean add) {
            Ticket ticket = new Ticket(owner, cell);
            if (add) {
                assertTrue(ready(cell), "synchronous load");
                if (staging != null) assertEquals(cell, staging.longValue());
                assertTrue(forced.add(ticket));
                additions++;
            } else assertTrue(forced.remove(ticket), "release of unowned cell");
        }
    };

    @Test void burstIsBoundedAndRepeatedUpkeepDoesNotDuplicate() {
        long[] cells = LongStream.range(0, 100).toArray();
        queue.reconcile(chunks, A, cells);
        assertTrue(forced.isEmpty());
        for (long i : cells) {
            queue.tick(chunks);
            assertEquals(i, staging.longValue());
            queue.reconcile(chunks, A, cells);
            loaded.add(i);
            queue.tick(chunks);
            assertEquals(i + 1, additions);
            assertNull(staging);
        }
        assertTrue(queue.idle());
    }

    @Test void shrinkAndExpiryCancelOnlyTheRightOwners() {
        queue.reconcile(chunks, A, new long[]{1, 2, 3});
        queue.reconcile(chunks, B, new long[]{1});
        loaded.add(1L);
        queue.tick(chunks);
        assertEquals(1, additions);
        queue.tick(chunks);
        assertEquals(2L, staging.longValue());
        queue.reconcile(chunks, A, new long[]{1});
        assertNull(staging);
        queue.tick(chunks);
        queue.reconcile(chunks, A, new long[]{});
        assertEquals(Set.of(new Ticket(B, 1)), forced);
        assertEquals(Set.of(B), queue.owners());
        assertTrue(queue.idle());
    }

    @Test void cancelledWhileColdNeverReturns() {
        queue.reconcile(chunks, A, new long[]{-5, -6});
        queue.tick(chunks);
        queue.reconcile(chunks, A, new long[]{});
        loaded.add(-5L);
        queue.tick(chunks);
        assertTrue(queue.idle());
        assertNull(staging);
        assertTrue(forced.isEmpty());
    }

    @Test void coldHeadDoesNotStarveOtherOwners() {
        queue.reconcile(chunks, A, new long[]{1});
        queue.reconcile(chunks, B, new long[]{2});
        loaded.add(2L);
        for (int i=0; i<610; i++) queue.tick(chunks);
        assertEquals(Set.of(new Ticket(B, 2)), forced);
        loaded.add(1L);
        queue.tick(chunks);
        assertEquals(2, additions);
        assertNull(staging);
    }

    @Test void restoreOnlyQueuesTheMissingPartOfAPaidClaim() {
        queue.record(A, 7);
        forced.add(new Ticket(A, 7));
        loaded.addAll(Set.of(7L, 8L, 9L));
        queue.reconcile(chunks, A, new long[]{7, 8, 9});
        queue.tick(chunks);
        assertEquals(1, additions);
        queue.tick(chunks);
        assertEquals(2, additions);
        assertEquals(3, forced.size());
        assertTrue(queue.idle());
    }
}
