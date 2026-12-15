package com.cybersicilian.exile_core.cyber;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** #2375: spatial cells' rooms stand in bays south of the anchor, never meeting each other or the store's floor. */
class CyberBaysTest {
    private static final UUID OWNER = UUID.randomUUID();
    private static final BlockPos ANCHOR = new BlockPos(128, 1, 128);

    private static List<CyberBays.Bay> fill(BlockPos size, int count) {
        List<CyberBays.Bay> owned = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos at = CyberBays.place(ANCHOR, owned, size).orElseThrow();
            owned.add(new CyberBays.Bay(OWNER, at, size));
        }
        return owned;
    }

    private static boolean meet(CyberBays.Bay a, CyberBays.Bay b) {
        return a.origin().getX() < b.origin().getX() + b.size().getX() && b.origin().getX() < a.origin().getX() + a.size().getX()
                && a.origin().getZ() < b.origin().getZ() + b.size().getZ() && b.origin().getZ() < a.origin().getZ() + a.size().getZ();
    }

    @Test
    void theFirstBayStandsSouthOfTheAnchorOnTheFloor() {
        BlockPos at = CyberBays.place(ANCHOR, List.of(), new BlockPos(16, 16, 16)).orElseThrow();
        assertEquals(new BlockPos(ANCHOR.getX() - CyberBays.WEST, ANCHOR.getY(), ANCHOR.getZ() + CyberBays.SOUTH), at);
        // The store's floor stands north of the anchor (CyberFloor: z from anchor - 15 to anchor - 3).
        assertTrue(at.getZ() > ANCHOR.getZ());
    }

    @Test
    void baysNeverMeetAndStayInTheOwnersRegion() {
        List<CyberBays.Bay> owned = fill(new BlockPos(128, 128, 128), 7 * 3);
        for (int i = 0; i < owned.size(); i++) {
            for (int j = i + 1; j < owned.size(); j++) assertTrue(!meet(owned.get(i), owned.get(j)), i + " meets " + j);
            CyberBays.Bay b = owned.get(i);
            // The Cyberspace mod's region is 4096 square with the entry 128 in from its corner.
            assertTrue(b.origin().getX() >= ANCHOR.getX() - 128 && b.origin().getX() + b.size().getX() <= ANCHOR.getX() - 128 + 4096);
            assertTrue(b.origin().getZ() + b.size().getZ() <= ANCHOR.getZ() - 128 + 4096);
            assertTrue(b.origin().getY() + b.size().getY() <= CyberBays.TOP);
        }
    }

    @Test
    void mixedSizesShareARow() {
        List<CyberBays.Bay> owned = new ArrayList<>(fill(new BlockPos(16, 16, 16), 1));
        BlockPos next = CyberBays.place(ANCHOR, owned, new BlockPos(2, 2, 2)).orElseThrow();
        assertEquals(owned.get(0).origin().getZ(), next.getZ());
        assertEquals(owned.get(0).origin().getX() + 16 + CyberBays.GAP, next.getX());
    }

    @Test
    void fullRowsAndOversizedCellsAreRefused() {
        assertEquals(Optional.empty(), CyberBays.place(ANCHOR, List.of(), new BlockPos(129, 2, 2)));
        int perRow = (CyberBays.ROW_LENGTH + CyberBays.GAP) / (128 + CyberBays.GAP);
        List<CyberBays.Bay> owned = fill(new BlockPos(128, 128, 128), perRow * CyberBays.ROWS);
        assertEquals(Optional.empty(), CyberBays.place(ANCHOR, owned, new BlockPos(128, 128, 128)));
    }
}
