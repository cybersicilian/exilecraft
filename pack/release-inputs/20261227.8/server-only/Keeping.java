package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_commons.keeping.TicketLedger;
import com.cybersicilian.exile_commons.keeping.TicketQueue;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

/**
 * Forces (or releases) the chunks of a claim. Tickets are re-checked every in-game day by {@link DailyTick}, which
 * reconciles each claim against what it holds: an unchanged paid claim makes no force or release calls, and a claim
 * that shrank releases only its lost ring (#2864).
 */
public final class Keeping {
    /** On load, saved tickets are kept only for claims that still exist in that level and still cover the chunk. */
    public static final TicketController CONTROLLER = new TicketController(ExileCommons.id("keeping"), Keeping::validate);
    private static final long[] NONE = new long[0];
    /** Each level's tickets from this controller; keyed weakly so a stopped server's levels drop out. */
    private static final Map<ServerLevel, TicketQueue> QUEUES = new WeakHashMap<>();
    private static final TicketType<ChunkPos> STAGING =
            TicketType.create("exile_keeping_stage", Comparator.comparingLong(ChunkPos::toLong));

    private Keeping() {
    }

    public static void registerController(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    /** Requests the claim's square when {@code keep}, nothing otherwise; touches only the cells that change. */
    public static void apply(ServerLevel level, ChunkKeeping.Claim claim, boolean keep) {
        claim.keepRequested = keep;
        hold(level, claim.id, keep ? claim.cells() : NONE);
    }

    /** Releases every ticket a claim id holds in this level, whatever its radius was when they were placed. */
    public static void release(ServerLevel level, UUID claimId) {
        hold(level, claimId, NONE);
    }

    /** Releases, in this level, the tickets of every claim id not in {@code live} (claims since removed). */
    public static void releaseAllBut(ServerLevel level, Set<UUID> live) {
        for (UUID owner : List.copyOf(queue(level).owners())) {
            if (!live.contains(owner)) {
                release(level, owner);
            }
        }
    }

    private static void hold(ServerLevel level, UUID owner, long[] wanted) {
        queue(level).reconcile(new Chunks(level), owner, wanted);
    }

    private static TicketQueue queue(ServerLevel level) {
        return QUEUES.computeIfAbsent(level, l -> new TicketQueue());
    }

    static void tick(ServerLevel level) {
        TicketQueue queue = QUEUES.get(level);
        if (queue != null && !queue.idle()) queue.tick(new Chunks(level));
    }

    // Never store a level reference in the weak map's values.
    private record Chunks(ServerLevel level) implements TicketQueue.Chunks {
        public boolean ready(long cell) {
            return level.getChunkSource().getChunkNow(TicketLedger.x(cell), TicketLedger.z(cell)) != null;
        }

        public void stage(long cell, boolean add) {
            ChunkPos pos = new ChunkPos(cell);
            // Distance zero asks for FULL without ticking or waiting. One outstanding cell per level.
            if (add) level.getChunkSource().addRegionTicket(STAGING, pos, 0, pos);
            else level.getChunkSource().removeRegionTicket(STAGING, pos, 0, pos);
        }

        public void keep(UUID owner, long cell, boolean add) {
            // NeoForge calls Level.getChunk synchronously on addition, so only add after ready().
            CONTROLLER.forceChunk(level, owner, TicketLedger.x(cell), TicketLedger.z(cell), add, true);
        }
    }

    /**
     * Drops saved tickets whose claim is gone, lies in another level, or no longer covers the chunk (a town that
     * shrank before the last save), and records the rest so the first upkeep reconciles against them.
     */
    private static void validate(ServerLevel level, TicketHelper helper) {
        Map<UUID, ChunkKeeping.Claim> claims = new HashMap<>();
        try {
            SettlementData data = SettlementData.get(level.getServer());
            String here = level.dimension().location().toString();
            for (ChunkKeeping.Claim c : data.claims()) {
                String dim = data.claimDimension(c);
                if (here.equals(dim == null ? Level.OVERWORLD.location().toString() : dim)) {
                    claims.put(c.id, c);
                }
            }
        } catch (RuntimeException e) {
            // Without the settlement data nothing can be judged: keep every saved ticket, as before (#2864).
            ExileCommons.LOG.warn("Keeping: settlement data unreadable on load; saved chunk tickets kept unchecked", e);
            TicketQueue kept = new TicketQueue();
            helper.getEntityTickets().forEach((owner, set) -> {
                for (long cell : set.ticking()) {
                    kept.record(owner, cell);
                }
            });
            QUEUES.put(level, kept);
            return;
        }
        TicketQueue ledger = new TicketQueue();
        helper.getBlockTickets().keySet().forEach(helper::removeAllTickets);   // the claims never place block tickets
        helper.getEntityTickets().forEach((owner, set) -> {
            ChunkKeeping.Claim claim = claims.get(owner);
            for (long cell : set.nonTicking()) {
                helper.removeTicket(owner, cell, false);   // nor non-ticking ones
            }
            for (long cell : set.ticking()) {
                if (claim != null && claim.covers(TicketLedger.x(cell), TicketLedger.z(cell))) {
                    ledger.record(owner, cell);
                } else {
                    helper.removeTicket(owner, cell, true);
                }
            }
        });
        QUEUES.put(level, ledger);
    }
}
