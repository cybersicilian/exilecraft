package com.cybersicilian.exile_frontier.gametest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * Chunks a GameTest keeps ticking past its own template, held by a ticket of the test's own rather than by
 * {@code setChunkForced} (#2565, #2643). A forced chunk is a flag, not a count: unforcing it at a test's end also
 * unforces it for every other test that needs it, and when that test is the last of its batch, the runner has by then
 * laid out the next batch right beside it and forced its templates' chunks. Those tests then wait for chunks that
 * never tick, and a test that hasn't started never times out, so the run wedges. A hold's ticket carries an id of its
 * own, so releasing it drops only this hold, never another test's ticket or the runner's forcing.
 *
 * <p>Each chunk gets what a forced chunk gets: ticket level 31 (entity ticking) with NeoForge's forced ticks. Chunks
 * load as forced ones do, through the chunk system; a test that needs them at once waits for them as before.
 */
public final class ChunkHold {
    /** Ticket distance 2: level 31 on each held chunk, as {@code setChunkForced} gives. */
    private static final int DISTANCE = 2;
    private static final TicketType<Long> TICKET = TicketType.create("exile_frontier_gametest_hold", Long::compare);
    private static final AtomicLong NEXT = new AtomicLong();

    private final ServerLevel level;
    private final long id = NEXT.incrementAndGet();
    private final List<ChunkPos> chunks;
    private boolean released;

    private ChunkHold(ServerLevel level, List<ChunkPos> chunks) {
        this.level = level;
        this.chunks = chunks;
        chunks.forEach(c -> level.getChunkSource().addRegionTicket(TICKET, c, DISTANCE, id, true));
    }

    /** Holds every chunk from {@code a} to {@code b} (inclusive, either corner first) until {@link #release}. */
    public static ChunkHold box(ServerLevel level, ChunkPos a, ChunkPos b) {
        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = Math.min(a.x, b.x); x <= Math.max(a.x, b.x); x++) {
            for (int z = Math.min(a.z, b.z); z <= Math.max(a.z, b.z); z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        return new ChunkHold(level, chunks);
    }

    /** Holds the square of chunks {@code radius} out from {@code centre} (radius 0: the one chunk). */
    public static ChunkHold around(ServerLevel level, ChunkPos centre, int radius) {
        return box(level, new ChunkPos(centre.x - radius, centre.z - radius), new ChunkPos(centre.x + radius, centre.z + radius));
    }

    /**
     * Releases this hold when the test ends, whether it passed, failed or timed out ({@link TestEnd}), for a test that
     * doesn't release it itself in its own cleanup. Releasing twice is harmless.
     */
    public ChunkHold untilEnd(GameTestHelper helper) {
        TestEnd.then(helper, this::release);
        return this;
    }

    /** Drops this hold's tickets; other holds and forced chunks keep theirs. Only the first call does anything. */
    public void release() {
        if (released) {
            return;
        }
        released = true;
        chunks.forEach(c -> level.getChunkSource().removeRegionTicket(TICKET, c, DISTANCE, id, true));
    }
}
