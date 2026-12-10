package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.keeping.ChunkKeeping.Claim;
import com.cybersicilian.exile_commons.keeping.TicketLedger;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Chunk tickets reconcile per claim: only the difference is forced or released (#2864). */
class TicketLedgerTest {
    private static Claim town(int radius) {
        UUID t = UUID.randomUUID();
        return new Claim(UUID.randomUUID(), t, t, false, -3, 5, radius, 0);
    }

    @Test
    void packMatchesVanillaChunkPosLayout() {
        long cell = TicketLedger.pack(-7, 12);
        assertEquals((-7L & 0xFFFFFFFFL) | (12L << 32), cell);
        assertEquals(-7, TicketLedger.x(cell));
        assertEquals(12, TicketLedger.z(cell));
        assertEquals(-30_000, TicketLedger.z(TicketLedger.pack(4, -30_000)));
    }

    @Test
    void unchangedPaidClaimTouchesNothing() {
        TicketLedger ledger = new TicketLedger();
        Claim c = town(2);
        assertEquals(25, ledger.reconcile(c.id, c.cells()).force().length);
        assertTrue(ledger.reconcile(c.id, c.cells()).none());
    }

    @Test
    void shrinkReleasesOnlyTheLostRing() {
        TicketLedger ledger = new TicketLedger();
        Claim c = town(2);
        ledger.reconcile(c.id, c.cells());
        c.radius = 1;
        TicketLedger.Change change = ledger.reconcile(c.id, c.cells());
        assertEquals(0, change.force().length);
        assertEquals(16, change.release().length);
        for (long cell : change.release()) {
            assertFalse(c.covers(TicketLedger.x(cell), TicketLedger.z(cell)));
        }
        assertEquals(9, ledger.heldBy(c.id).size());
    }

    @Test
    void demotionAndUnpaidExpiryReleaseEverything() {
        TicketLedger ledger = new TicketLedger();
        Claim c = town(1);
        ledger.reconcile(c.id, c.cells());
        assertEquals(9, ledger.reconcile(c.id, new long[0]).release().length);
        assertFalse(ledger.owners().contains(c.id));
        c.radius = -1;   // a tier with no town keeping
        assertEquals(0, c.cells().length);
        assertFalse(c.covers(c.chunkX, c.chunkZ));
    }

    @Test
    void staleOuterRingFromASaveIsReleased() {
        Claim c = town(2);
        TicketLedger loaded = new TicketLedger();
        for (long cell : c.cells()) {
            loaded.record(c.id, cell);   // the save still holds the old radius
        }
        c.radius = 1;
        TicketLedger.Change change = loaded.reconcile(c.id, c.cells());
        assertEquals(16, change.release().length);
        assertEquals(0, change.force().length);
    }

    @Test
    void overlappingClaimsKeepTheirOwnTickets() {
        TicketLedger ledger = new TicketLedger();
        Claim a = town(1);
        Claim b = new Claim(UUID.randomUUID(), a.town, UUID.randomUUID(), true, a.chunkX + 1, a.chunkZ, 1, 3);
        ledger.reconcile(a.id, a.cells());
        ledger.reconcile(b.id, b.cells());
        assertEquals(9, ledger.reconcile(b.id, new long[0]).release().length);
        assertEquals(9, ledger.heldBy(a.id).size());
        assertTrue(ledger.reconcile(a.id, a.cells()).none());
    }
}
