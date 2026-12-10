package com.cybersicilian.exile_core.inventory;

import static com.cybersicilian.exile_core.inventory.InventoryLayout.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InventoryRowsTest {
    @Test
    void everythingOpenIsTheFullPanel() {
        InventoryRows full = InventoryRows.of(36, 3);
        assertEquals(InventoryRows.FULL, full);
        assertEquals(HEIGHT, full.height());
        assertEquals(HEAD_Y, full.headY());
        assertEquals(OWN_Y, full.ownY(9));
        assertEquals(HOTBAR_Y, full.hotbarY());
        assertEquals(COLUMN_SLOTS, full.columnSlots());
    }

    @Test
    void theStartIsOneRowUnderTheBody() {
        InventoryRows start = InventoryRows.of(0, 1);
        assertEquals(HEIGHT - 6 * SLOT, start.height());
        assertEquals(PACK_Y + (HEAD_Y - PACK_Y - PACK_ROWS * SLOT), start.headY(), "the head line right under the body");
        assertEquals(start.headY() + OWN_Y - HEAD_Y, start.ownY(27), "the open row is the one above the hotbar");
        assertEquals(start.ownY(27) + SLOT + HOTBAR_Y - OWN_Y - 3 * SLOT, start.hotbarY());
    }

    @Test
    void rowsOpenTowardTheTop() {
        InventoryRows two = InventoryRows.of(0, 2);
        assertEquals(two.headY() + OWN_Y - HEAD_Y, two.ownY(18));
        InventoryRows pack = InventoryRows.of(18, 1);
        assertEquals(PACK_Y, pack.packY(9), "the pack's second row is over its first");
        assertEquals(PACK_Y + SLOT, pack.packY(0));
        assertTrue(pack.packY(0) + SLOT <= pack.headY());
    }

    @Test
    void aPartFilledPackRowShows() {
        assertEquals(1, InventoryRows.of(1, 1).pack());
        assertEquals(2, InventoryRows.of(10, 1).pack());
        assertEquals(PACK_ROWS, InventoryRows.of(99, 9).pack());
        assertEquals(OWN_ROWS, InventoryRows.of(99, 9).own());
    }

    @Test
    void theAccessoryColumnStaysBesideThePanel() {
        for (int packSlots = 0; packSlots <= 36; packSlots += 9) {
            for (int own = 0; own <= OWN_ROWS; own++) {
                InventoryRows rows = InventoryRows.of(packSlots, own);
                assertTrue(2 * COLUMN_CAP + rows.columnSlots() * SLOT <= rows.height());
                assertEquals(COLUMN_Y, rows.columnY(rows.columnSlots()), "the next column starts at the top");
            }
        }
        assertEquals(2, InventoryRows.of(0, 1).columns(11));
        assertEquals(0, InventoryRows.of(0, 1).columns(0));
    }
}
