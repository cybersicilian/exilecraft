package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.work.job.JobBook;
import com.cybersicilian.exile_command.net.JobNetwork.Book;
import com.cybersicilian.exile_command.net.JobNetwork.Row;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StaffingChangeTest {
    private final UUID town = UUID.randomUUID();
    private Row row(int posts) { return new Row("builder", "", 0, posts, 0, false, false, "", List.of()); }
    private Book sheet(Row r) { return new Book(town, 1, List.of(r), true, false, 1); }

    @Test void onlyThePaintedPlusAndMinusButtonsAlterTheCount() {
        var r = row(4);
        var book = sheet(r);
        for (int dx = -1; dx <= 45; dx++) {
            var order = StaffingChange.adjust(book, r, dx, 0, false);
            if (dx >= 0 && dx < 14) assertEquals(3, order.order().value());
            else if (dx >= 31 && dx < 45) assertEquals(5, order.order().value());
            else assertNull(order);
            if (order != null) assertFalse(order.review());
        }
        assertTrue(StaffingChange.adjust(book, r, 23, 1, true).review());
        assertFalse(StaffingChange.adjust(book, r, 23, 1, false).review());
        assertNull(StaffingChange.adjust(sheet(row(0)), row(0), 0, 0, false));
        var max = row(JobBook.MAX_POSTS);
        assertNull(StaffingChange.adjust(sheet(max), max, 36, 0, false));
    }

    @Test void reviewPopulatedClosuresAndReleaseOnReassignment() {
        var r = row(4);
        var check = StaffingChange.toggle(sheet(r), r);
        assertTrue(check.review());
        assertTrue(check.current(sheet(r)));
        assertFalse(check.current(sheet(row(5))));
        assertFalse(check.current(new Book(UUID.randomUUID(), 1, List.of(r), true, false, 1)));
        var viewer = new Book(town, 1, List.of(r), false, false, 1);
        assertFalse(check.current(viewer));
        assertNull(StaffingChange.toggle(viewer, r));
        assertNull(StaffingChange.adjust(viewer, r, 36, 0, false));
        assertFalse(StaffingChange.toggle(sheet(row(0)), row(0)).review());
        for (int n=0; n<2; n++) {
            var staffed = new Row("miner", "", n, 0, 1 - n, false, false, "", List.of());
            assertTrue(StaffingChange.toggle(sheet(staffed), staffed).review());
        }
        for (int width = 298; width <= 458; width++) {
            int extra = width - 298;
            int lamp = 88 + extra / 4 + 33 + extra / 16 + 45;
            for (int dx = lamp - 45; dx < lamp + 19; dx++) assertFalse(StaffingChange.confirm(dx, width));
            assertTrue(StaffingChange.confirm(width - 2, width));
            assertFalse(StaffingChange.confirm(width, width));
        }
    }
}
