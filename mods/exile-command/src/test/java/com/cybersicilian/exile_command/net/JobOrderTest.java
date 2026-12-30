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
        var close = new Order(Act.CLOSE, "builder", 1, List.of(), town, 0);
        assertTrue(close.current(town, jobs));
        jobs.close("builder", true);
        assertFalse(close.current(town, jobs));
        assertFalse(new Order(Act.POSTS, "builder", 3, List.of(), town, 2).current(town, jobs));
        var stop = new Order(Act.TASK, "cut", 1, List.of(), town, 0);
        assertTrue(stop.current(town, jobs));
        jobs.off("cut", true);
        assertFalse(stop.current(town, jobs));
    }

    @Test void permissionAndVersionReturnWithTheJobBook() {
        var row = new JobNetwork.Row("builder", "", 1, 3, 0, false, false, "no_room:workshop", List.of());
        var book = new JobNetwork.Book(town, 0, List.of(row), false, true);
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
