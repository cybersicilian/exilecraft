package com.cybersicilian.exile_core.gametest;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.slf4j.Logger;

/**
 * Bounds the wait vanilla's test timeout does not cover (#3092). {@code GameTestInfo.tick} counts nothing, the
 * timeout included, until every chunk of the test's structure box is entity-ticking, so a chunk that never gets there
 * hangs the whole run. {@code GameTestServer} ticks flat out (its {@code waitUntilNextTick} never sleeps), so ticks
 * say nothing about how long async chunk IO has had: the limits here are wall-clock seconds, with a tick floor so a
 * single long server tick cannot trip them.
 *
 * <ol>
 *   <li>After {@value #NUDGE_SECONDS} s, logs each blocked chunk's state (the cause, before any recovery), then adds a
 *   per-test region ticket with forced ticks, re-forces and synchronously loads the chunk. The ticket goes when the
 *   test ends.</li>
 *   <li>After {@link #failSeconds()} s (default {@value #DEFAULT_FAIL_SECONDS}, {@value #TIMEOUT_ENV} overrides), the
 *   caller fails the test with the same diagnosis, so the batch ends and the run goes on.</li>
 * </ol>
 */
public final class GameTestWatchdog {
    public static final String TIMEOUT_ENV = "EXILE_GAMETEST_LOAD_TIMEOUT";
    public static final int NUDGE_SECONDS = 15;
    public static final int DEFAULT_FAIL_SECONDS = 120;
    /** Both limits also need this many waiting ticks, so a server thread stuck in one tick is not blamed on the test. */
    public static final int MIN_WAIT_TICKS = 200;
    private static final int TICKET_DISTANCE = 2;

    private static final Logger LOG = LogUtils.getLogger();
    private static final TicketType<Long> TICKET = TicketType.create("exile_core_gametest_watchdog", Long::compare);
    private static final AtomicLong NEXT_ID = new AtomicLong();
    private static final int FAIL_SECONDS = parseSeconds(System.getenv(TIMEOUT_ENV));

    private GameTestWatchdog() {}

    static int parseSeconds(String raw) {
        if (raw == null || raw.isBlank()) return DEFAULT_FAIL_SECONDS;
        try {
            return Math.max(NUDGE_SECONDS + 5, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException ignored) {
            return DEFAULT_FAIL_SECONDS;
        }
    }

    public static int failSeconds() {
        return FAIL_SECONDS;
    }

    /** One test's wait for its structure chunks; the mixin keeps one per {@link GameTestInfo}. */
    public static final class Wait {
        private long startedNanos;
        private int ticks;
        private boolean nudged;

        /**
         * Called each tick the test is still waiting for its chunks. Returns the failure to report, or {@code null} to
         * keep waiting.
         */
        public Throwable tick(GameTestInfo info) {
            StructureBlockEntity structure = info.getStructureBlockEntity();
            if (structure == null) return null; // vanilla fails this case itself
            if (ticks++ == 0) startedNanos = System.nanoTime();
            long seconds = (System.nanoTime() - startedNanos) / 1_000_000_000L;
            if (ticks < MIN_WAIT_TICKS || seconds < NUDGE_SECONDS) return null;
            ServerLevel level = info.getLevel();
            List<ChunkPos> blocked = blocked(level, structure);
            if (!nudged) {
                nudged = true;
                if (!blocked.isEmpty()) nudge(info, level, blocked, seconds);
                return null;
            }
            if (seconds < FAIL_SECONDS) return null;
            String msg = "GameTest " + info.getTestName() + " waited " + seconds + " s (" + ticks
                    + " ticks) for its structure chunks to become entity-ticking (#3092): "
                    + (blocked.isEmpty() ? "all report ticking now, structure placement stalled" : diagnose(level, blocked));
            LOG.error(msg);
            return new GameTestAssertException(msg);
        }
    }

    /** The chunks vanilla's {@code GameTestInfo.tick} waits on that are not yet entity-ticking. */
    private static List<ChunkPos> blocked(ServerLevel level, StructureBlockEntity structure) {
        return StructureUtils.getStructureBoundingBox(structure).intersectingChunks()
                .filter(c -> !level.isPositionEntityTicking(c.getWorldPosition()))
                .toList();
    }

    private static String diagnose(ServerLevel level, List<ChunkPos> chunks) {
        StringBuilder sb = new StringBuilder();
        for (ChunkPos c : chunks) {
            if (!sb.isEmpty()) sb.append("; ");
            sb.append("chunk ").append(c)
                    .append(" [forced=").append(level.getForcedChunks().contains(c.toLong()))
                    .append(", hasChunk=").append(level.getChunkSource().hasChunk(c.x, c.z))
                    .append(", canPositionTick=").append(level.isNaturalSpawningAllowed(c))
                    .append(", inEntityTickingRange=")
                    .append(level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(c.toLong()))
                    .append(']');
        }
        return sb.toString();
    }

    private static void nudge(GameTestInfo info, ServerLevel level, List<ChunkPos> blocked, long seconds) {
        LOG.warn("GameTest {} waited {} s for chunks to become entity-ticking (#3092), re-forcing: {}",
                info.getTestName(), seconds, diagnose(level, blocked));
        long ticketId = NEXT_ID.incrementAndGet();
        for (ChunkPos c : blocked) {
            level.getChunkSource().addRegionTicket(TICKET, c, TICKET_DISTANCE, ticketId, true);
            level.setChunkForced(c.x, c.z, true);
            level.getChunk(c.x, c.z);
        }
        Runnable release = () -> blocked.forEach(
                c -> level.getChunkSource().removeRegionTicket(TICKET, c, TICKET_DISTANCE, ticketId, true));
        info.addListener(new GameTestListener() {
            private boolean released;

            private void releaseOnce() {
                if (released) return;
                released = true;
                release.run();
            }

            @Override
            public void testStructureLoaded(GameTestInfo i) {}

            @Override
            public void testPassed(GameTestInfo i, GameTestRunner runner) {
                releaseOnce();
            }

            @Override
            public void testFailed(GameTestInfo i, GameTestRunner runner) {
                releaseOnce();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo fresh, GameTestRunner runner) {
                releaseOnce();
            }
        });
    }
}
