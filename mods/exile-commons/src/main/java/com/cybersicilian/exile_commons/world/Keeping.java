package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_commons.keeping.TicketLedger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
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
    private static final Map<ServerLevel, TicketLedger> LEDGERS = new WeakHashMap<>();

    private Keeping() {
    }

    public static void registerController(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    /** Holds exactly the claim's square when {@code keep}, nothing otherwise; touches only the cells that change. */
    public static void apply(ServerLevel level, ChunkKeeping.Claim claim, boolean keep) {
        hold(level, claim.id, keep ? claim.cells() : NONE);
    }

    /** Releases every ticket a claim id holds in this level, whatever its radius was when they were placed. */
    public static void release(ServerLevel level, UUID claimId) {
        hold(level, claimId, NONE);
    }

    /** Releases, in this level, the tickets of every claim id not in {@code live} (claims since removed). */
    public static void releaseAllBut(ServerLevel level, Set<UUID> live) {
        for (UUID owner : List.copyOf(ledger(level).owners())) {
            if (!live.contains(owner)) {
                release(level, owner);
            }
        }
    }

    private static void hold(ServerLevel level, UUID owner, long[] wanted) {
        TicketLedger.Change change = ledger(level).reconcile(owner, wanted);
        for (long cell : change.release()) {
            CONTROLLER.forceChunk(level, owner, TicketLedger.x(cell), TicketLedger.z(cell), false, true);
        }
        for (long cell : change.force()) {
            CONTROLLER.forceChunk(level, owner, TicketLedger.x(cell), TicketLedger.z(cell), true, true);
        }
    }

    private static TicketLedger ledger(ServerLevel level) {
        return LEDGERS.computeIfAbsent(level, l -> new TicketLedger());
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
            TicketLedger kept = new TicketLedger();
            helper.getEntityTickets().forEach((owner, set) -> {
                for (long cell : set.ticking()) {
                    kept.record(owner, cell);
                }
            });
            LEDGERS.put(level, kept);
            return;
        }
        TicketLedger ledger = new TicketLedger();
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
        LEDGERS.put(level, ledger);
    }
}
