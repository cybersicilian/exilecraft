package com.cybersicilian.exile_core.gametest;

import com.cybersicilian.exile_core.world.update.WorldUpdates;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.slf4j.Logger;

/**
 * Watchdog for GameTests stalled before execution (#3092): vanilla {@code GameTestInfo.tick} does not advance its
 * timeout counter while any chunk of the test's structure box reports {@code isPositionEntityTicking == false}, so a
 * race with the previous batch's unforce or a slow entity-section load hangs the entire run forever.
 *
 * <p>Called from {@code mixin.gametest.GameTestWatchdogMixin}:
 * <ol>
 *   <li>After {@value #NUDGE_TICKS} ticks waiting to start, adds a per-test region ticket (distance 2, forceTicks true)
 *   and forces/loads each non-ticking chunk, releasing the ticket automatically when the test ends.</li>
 *   <li>After {@link #maxWaitTicks()} ticks (default {@value #DEFAULT_MAX_WAIT_TICKS}, overridable via
 *   {@value #TIMEOUT_ENV}), fails the test with a diagnostic listing every stalled chunk's {@code forced},
 *   {@code hasChunk}, {@code inEntityTickingRange}, {@code canPositionTick}, and {@code isPositionEntityTicking}
 *   states instead of hanging the server.</li>
 * </ol>
 */
public final class GameTestWatchdog {
    public static final String TIMEOUT_ENV = "EXILE_GAMETEST_LOAD_TIMEOUT";
    public static final int NUDGE_TICKS = 80;
    public static final int DEFAULT_MAX_WAIT_TICKS = 600;
    private static final int TICKET_DISTANCE = 2;

    private static final Logger LOG = LogUtils.getLogger();
    private static final TicketType<Long> TICKET = TicketType.create("exile_core_gametest_watchdog", Long::compare);
    private static final AtomicLong NEXT_ID = new AtomicLong();
    private static final int MAX_WAIT = parseTimeout(System.getenv(TIMEOUT_ENV));

    private GameTestWatchdog() {}

    static int parseTimeout(String raw) {
        if (raw == null || raw.isBlank()) return DEFAULT_MAX_WAIT_TICKS;
        try {
            return Math.max(NUDGE_TICKS + 20, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException ignored) {
            return DEFAULT_MAX_WAIT_TICKS;
        }
    }

    public static int maxWaitTicks() {
        return MAX_WAIT;
    }

    /**
     * Called once per tick while a {@link GameTestInfo} has not yet started execution. Returns {@code true} if the
     * watchdog nudged the test's chunks on this tick.
     */
    public static boolean onWaiting(GameTestInfo info, int waitTicks, boolean alreadyNudged) {
        ServerLevel level = info.getLevel();
        if (level == null) return alreadyNudged;
        if (!alreadyNudged && waitTicks >= NUDGE_TICKS) {
            List<ChunkPos> chunks = testChunks(info);
            List<ChunkPos> stalled = nonTicking(level, chunks);
            if (!stalled.isEmpty()) {
                long ticketId = NEXT_ID.incrementAndGet();
                for (ChunkPos c : stalled) {
                    level.getChunkSource().addRegionTicket(TICKET, c, TICKET_DISTANCE, ticketId, true);
                    level.setChunkForced(c.x, c.z, true);
                    level.getChunk(c.x, c.z);
                }
                LOG.warn("GameTest {} waited {} ticks for {} chunk(s) to become entity-ticking; re-forced with watchdog ticket {}: {}",
                        info.getTestName(), waitTicks, stalled.size(), ticketId, stalled);
                releaseOnEnd(info, level, stalled, ticketId);
            }
            return true;
        }
        if (waitTicks >= MAX_WAIT) {
            List<ChunkPos> chunks = testChunks(info);
            String detail = diagnose(level, chunks);
            String msg = "GameTest " + info.getTestName() + " stalled for " + waitTicks
                    + " ticks waiting for structure chunks to become entity-ticking (#3092): " + detail;
            LOG.error(msg);
            info.fail(new GameTestAssertException(msg));
        }
        return alreadyNudged;
    }

    private static List<ChunkPos> testChunks(GameTestInfo info) {
        Set<ChunkPos> out = new LinkedHashSet<>();
        BlockPos origin = info.getStructureBlockPos();
        if (origin != null) {
            out.add(new ChunkPos(origin));
        }
        net.minecraft.world.level.block.entity.StructureBlockEntity be = info.getStructureBlockEntity();
        if (be != null) {
            BlockPos base = be.getBlockPos().offset(be.getStructurePos());
            net.minecraft.core.Vec3i size = be.getStructureSize();
            int span = Math.max(Math.abs(size.getX()), Math.abs(size.getZ()));
            int x0 = (base.getX() - span) >> 4;
            int x1 = (base.getX() + span) >> 4;
            int z0 = (base.getZ() - span) >> 4;
            int z1 = (base.getZ() + span) >> 4;
            for (int cx = x0; cx <= x1; cx++) {
                for (int cz = z0; cz <= z1; cz++) {
                    out.add(new ChunkPos(cx, cz));
                }
            }
        }
        return List.copyOf(out);
    }

    private static List<ChunkPos> nonTicking(ServerLevel level, List<ChunkPos> chunks) {
        List<ChunkPos> stalled = new ArrayList<>();
        for (ChunkPos c : chunks) {
            if (!level.isPositionEntityTicking(c.getWorldPosition())) {
                stalled.add(c);
            }
        }
        return stalled;
    }

    private static String diagnose(ServerLevel level, List<ChunkPos> chunks) {
        if (chunks.isEmpty()) return "no structure block position recorded yet";
        DistanceManager dm = ((com.cybersicilian.exile_core.mixin.world.ServerChunkCacheDistanceAccess) level.getChunkSource())
                .exile$distanceManager();
        var entities = level instanceof WorldUpdates.LevelEntities le ? le.exile$entities() : null;
        StringBuilder sb = new StringBuilder();
        for (ChunkPos c : chunks) {
            boolean ticking = level.isPositionEntityTicking(c.getWorldPosition());
            if (ticking && chunks.size() > 1) continue;
            if (!sb.isEmpty()) sb.append("; ");
            long key = c.toLong();
            boolean forced = level.getForcedChunks().contains(key);
            boolean hasChunk = level.getChunkSource().hasChunk(c.x, c.z);
            boolean inRange = dm.inEntityTickingRange(key);
            String canTick = entities == null ? "?" : Boolean.toString(entities.canPositionTick(c.getWorldPosition()));
            sb.append("chunk ").append(c)
                    .append(" [forced=").append(forced)
                    .append(", hasChunk=").append(hasChunk)
                    .append(", inEntityTickingRange=").append(inRange)
                    .append(", canPositionTick=").append(canTick)
                    .append(", isPositionEntityTicking=").append(ticking)
                    .append(']');
        }
        return sb.isEmpty() ? "all " + chunks.size() + " chunk(s) report ticking now (structure placement stalled)" : sb.toString();
    }

    private static void releaseOnEnd(GameTestInfo info, ServerLevel level, List<ChunkPos> chunks, long ticketId) {
        Runnable release = new Runnable() {
            private boolean done;

            @Override
            public void run() {
                if (done) return;
                done = true;
                for (ChunkPos c : chunks) {
                    level.getChunkSource().removeRegionTicket(TICKET, c, TICKET_DISTANCE, ticketId, true);
                }
            }
        };
        info.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo i) {}

            @Override
            public void testPassed(GameTestInfo i, GameTestRunner runner) {
                release.run();
            }

            @Override
            public void testFailed(GameTestInfo i, GameTestRunner runner) {
                release.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo fresh, GameTestRunner runner) {
                release.run();
            }
        });
    }
}
