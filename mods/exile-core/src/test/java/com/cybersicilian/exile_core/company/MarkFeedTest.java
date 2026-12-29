package com.cybersicilian.exile_core.company;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.company.CompanyNet.Mark;
import com.cybersicilian.exile_core.company.CompanyNet.Marks;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class MarkFeedTest {
    private final Mark first = new Mark("Ally", 4, 2, 1);
    private final Mark second = new Mark("Scout", 1, 3, -1);
    private final UUID group = UUID.randomUUID();
    private final MarkFeed feed = new MarkFeed();
    private final List<Marks> sent = new ArrayList<>();

    @Test void idleFeedRebasesAndClearsOnExit() {
        var rows = List.of(first, second);
        for (int tick = 0; tick < 200; tick += 20) feed.update(group, this, rows, tick, sent::add);
        assertEquals(1, sent.size());
        feed.update(group, this, rows, 200, sent::add);
        feed.update(group, new Object(), rows, 220, sent::add);
        feed.update(null, this, List.of(), 240, sent::add);
        assertEquals(4, sent.size());
        assertTrue(sent.stream().allMatch(m -> m.changed() == 0));
        assertTrue(sent.getLast().apply(rows).isEmpty());
    }

    @Test void permissionAndLastBitRoundTrip() {
        List<Mark> old = java.util.Collections.nCopies(64, first);
        var now = new ArrayList<>(old);
        now.set(0, new Mark(first.name(), first.x(), first.z(), Mark.NO_HEALTH));
        now.set(63, second);
        feed.update(group, this, old, 0, sent::add);
        feed.update(group, this, now, 20, sent::add);
        var delta = sent.getLast();
        assertEquals(2, delta.marks().size());
        assertEquals(Long.MIN_VALUE | 1, delta.changed());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Marks.CODEC.encode(buf, delta);
            var decoded = Marks.CODEC.decode(buf);
            assertFalse(buf.isReadable());
            assertEquals(now, decoded.apply(old));
            assertTrue(decoded.apply(List.of()).isEmpty());
        } finally { buf.release(); }
    }

    @Test void failedSendRetriesAndNewGroupGetsItsOwnSnapshot() {
        feed.update(group, this, List.of(first, second), 0, sent::add);
        var rows = List.of(second, second);
        assertFalse(feed.update(group, this, rows, 20, m -> false));
        feed.update(group, this, rows, 40, sent::add);
        assertEquals(1, sent.getLast().changed());
        feed.update(UUID.randomUUID(), this, rows, 60, sent::add);
        assertEquals(0, sent.getLast().changed());
        assertEquals(rows, sent.getLast().marks());
    }

    @Test void randomMovementMatchesFullSnapshots() {
        var rng = new java.util.Random(3798);
        List<Mark> client = List.of();
        var server = new ArrayList<Mark>();
        for (int i = 0; i < 2000; i++) {
            if (server.isEmpty() || server.size() < 64 && rng.nextInt(8) == 0) server.add(first);
            else if (rng.nextInt(8) == 0) server.removeLast();
            else server.set(rng.nextInt(server.size()), new Mark("P", i, 2, rng.nextBoolean() ? 1 : -1));
            sent.clear();
            feed.update(group, this, server, i * 20, sent::add);
            if (!sent.isEmpty()) client = sent.getFirst().apply(client);
            assertEquals(server, client);
        }
    }
}
