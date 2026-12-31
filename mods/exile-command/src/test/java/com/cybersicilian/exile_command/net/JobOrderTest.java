package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.work.job.JobBook;
import com.cybersicilian.exile_command.net.JobNetwork.Act;
import com.cybersicilian.exile_command.net.JobNetwork.Order;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JobOrderTest {
    private final UUID town = UUID.randomUUID();
    private final JobBook jobs = new JobBook();

    @Test void anOldCommanderCannotUndoTheNewRosterOrMoveItToAnotherTown() {
        var hire = new Order(Act.POSTS, "builder", 1, List.of(), town, 0);
        assertFalse(hire.current(UUID.randomUUID(), jobs));
        assertTrue(hire.current(town, jobs));
        jobs.posts("builder", 2);
        assertFalse(hire.current(town, jobs));
        assertFalse(new Order(Act.POSTS, "builder", JobBook.MAX_POSTS + 1, List.of(), town, 2).current(town, jobs));
        var close = new Order(Act.CLOSE, "builder", 1, List.of(), town, 2);
        assertTrue(close.current(town, jobs));
        jobs.close("builder", true);
        assertFalse(close.current(town, jobs));
        assertFalse(new Order(Act.POSTS, "builder", 3, List.of(), town, 2).current(town, jobs));
        var stop = new Order(Act.TASK, "cut", 1, List.of(), town, 0);
        assertTrue(stop.current(town, jobs));
        jobs.off("cut", true);
        assertFalse(stop.current(town, jobs));
    }

    @Test void closingATradeReviewsPreciselyThePostsBeingRemoved() {
        for (int n = 0; n <= JobBook.MAX_POSTS; n++) {
            jobs.close("miner", false);
            jobs.posts("miner", n);
            var row = new JobNetwork.Row("miner", "", 1, n, 0, false, false, "", List.of());
            var close = Order.toggle(town, row);
            var reopen = Order.toggle(town, new JobNetwork.Row("miner", "", 0, 0, 0, true, false, "", List.of()));
            assertFalse(reopen.current(town, jobs));
            assertTrue(close.current(town, jobs));
            assertFalse(close.current(UUID.randomUUID(), jobs));
            assertFalse(new Order(Act.CLOSE, "miner", 2, List.of(), town, n).current(town, jobs));
            jobs.posts("miner", n == 0 ? 1 : n - 1);
            assertFalse(close.current(town, jobs));
            jobs.posts("miner", n);
            jobs.posts("builder", 2);
            var buf = Unpooled.buffer();
            try {
                Order.CODEC.encode(buf, close);
                Order.CODEC.encode(buf, reopen);
                assertEquals(close, Order.CODEC.decode(buf));
                assertTrue(close.current(town, jobs));
                jobs.close("miner", true);
                assertEquals(0, jobs.posts("miner"));
                assertEquals(2, jobs.posts("builder"));
                assertFalse(close.current(town, jobs));
                assertTrue(Order.CODEC.decode(buf).current(town, jobs));
                assertFalse(buf.isReadable());
            } finally { buf.release(); }
        }
    }

    @Test void anotherCommanderCannotMoveOrReleaseAnUpdatedGroup() {
        var worker = UUID.randomUUID();
        var group = List.of(1, 2);
        var old = new Order(Act.PIN, "toolsmith", 0, group, town, jobs.pinVersion());
        assertTrue(old.current(town, jobs));
        jobs.posts("miner", 2);
        assertTrue(old.current(town, jobs));
        jobs.pin(worker, "weaponsmith");
        assertFalse(old.current(town, jobs));
        var release = new Order(Act.PIN, "", 0, group, town, jobs.pinVersion());
        jobs.pin(worker, "weaponsmith");
        assertTrue(release.current(town, jobs));
        jobs.pin(worker, "toolsmith");
        assertFalse(release.current(town, jobs));
        jobs.pin(worker, "");
        assertFalse(old.current(town, jobs));
        jobs.pin(worker, "farmer");
        var after = new Order(Act.PIN, "toolsmith", 0, group, town, jobs.pinVersion());
        assertTrue(after.current(town, jobs));
        assertTrue(jobs.prune(java.util.Set.of()));
        assertFalse(after.current(town, jobs));
    }

    @Test void permissionAndVersionReturnWithTheJobBook() {
        var row = new JobNetwork.Row("builder", "", 1, 3, 0, false, false, "no_room:workshop", List.of());
        var book = new JobNetwork.Book(town, 0, List.of(row), false, true, 173);
        var change = new Order(Act.POSTS, "builder", 4, List.of(), town, 3);
        var buf = Unpooled.buffer();
        try {
            JobNetwork.Book.CODEC.encode(buf, book);
            Order.CODEC.encode(buf, change);
            assertEquals(book, JobNetwork.Book.CODEC.decode(buf));
            assertEquals(change, Order.CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }
}
