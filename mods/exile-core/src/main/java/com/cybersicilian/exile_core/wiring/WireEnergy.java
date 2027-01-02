package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile.rules.wiring.WireColour;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * Moves FE for one tile. Energy enters a colour's network at a block connection set to take it (extract or both),
 * pulled each tick or pushed in by the block, and goes straight on to the network's connections that give it out
 * (insert or both), taking turns so every machine gets its share. Each connection moves at most
 * {@link Wiring#RATE} FE a tick. The wires hold nothing. A redstone signal into the tile stops it taking energy in,
 * a breaker in the line.
 *
 * <p>Capability lookups go through NeoForge's {@link BlockCapabilityCache} on the server: one per own face and one per
 * network end, invalidated by NeoForge when the block there changes; the network ends are dropped when this tile's
 * walk of a colour goes stale ({@link WireGrid.Net}), which only a change on or beside that network does. Before,
 * every transfer looked each storage up twice (simulate, then real), and any wire change anywhere re-walked every
 * network (#2261 item 4).
 */
final class WireEnergy {
    private final WireBundleBlockEntity be;
    private final int[] used = new int[24];
    private int[] previous;
    private long previousTick = Long.MIN_VALUE;

    /** Read a complete tick even when Jade polls halfway through the next one. */
    int transferred(long tick, WireColour colour) {
        int[] counts = tick == usedTick ? used : tick == previousTick ? previous : null;
        if (counts == null) return 0;
        int first = colour.ordinal() * 6;
        int total = 0;
        for (int i = first; i < first + 6; i++) total += counts[i];
        return total;
    }

    private long lastCredit = -40;
    private long usedTick = Long.MIN_VALUE;
    private final WireGrid.Net[] nets = new WireGrid.Net[4];
    private final int[] turn = new int[4];
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IEnergyStorage, Direction>[] own = new BlockCapabilityCache[6];
    private final Map<WireGrid.End, BlockCapabilityCache<IEnergyStorage, Direction>> far = new HashMap<>();

    WireEnergy(WireBundleBlockEntity be) { this.be = be; }

    /** One tick: pull from every block connection that gives energy into the wire. */
    void pull() {
        Level level = be.getLevel();
        if (level == null) return;
        WireLook look = be.look();
        // most bundles take no energy from any block: say so before the breaker's six signal reads (FPS pass, 4 Dec)
        if (!extractsAnywhere(look) || breaker(level)) return;
        for (WireColour c : WireColour.values()) {
            for (Direction d : Direction.values()) {
                if (!look.toBlock(c, d) || !be.mode(c, d).extracts()) continue;
                IEnergyStorage src = own(level, d);
                if (src == null || !src.canExtract()) continue;
                int limit = budget(level, c, d);
                // Two service arms may expose the same receiver. Never sum uncommitted quotes.
                int offer = limit > 0 ? Math.min(limit, src.extractEnergy(limit, true)) : 0;
                if (offer > 0) spend(c, d, deliver(level, c, offer, d, false, src));
            }
        }
    }

    /** The storage a neighbour pushing in on {@code side} sees, or null when no colour takes energy there. */
    @Nullable IEnergyStorage face(@Nullable Direction side) {
        if (side == null) return null;
        WireLook look = be.look();
        for (WireColour c : WireColour.values()) {
            if (look.toBlock(c, side) && be.mode(c, side).extracts()) return new Face(side);
        }
        return null;
    }

    private boolean extractsAnywhere(WireLook look) {
        for (WireColour c : WireColour.values()) {
            for (Direction d : Direction.values()) {
                if (look.toBlock(c, d) && be.mode(c, d).extracts()) return true;
            }
        }
        return false;
    }

    private boolean breaker(Level level) { return level.hasNeighborSignal(be.getBlockPos()); }

    private int budget(Level level, WireColour c, Direction d) {
        if (level.getGameTime() != usedTick) {
            if (usedTick == level.getGameTime() - 1) {
                if (previous == null) previous = new int[used.length];
                System.arraycopy(used, 0, previous, 0, used.length);
                previousTick = usedTick;
            }
            usedTick = level.getGameTime();
            Arrays.fill(used, 0);
        }
        return Math.max(0, Wiring.RATE - used[c.ordinal() * 6 + d.get3DDataValue()]);
    }

    private void spend(WireColour c, Direction d, int fe) { used[c.ordinal() * 6 + d.get3DDataValue()] += fe; }

    /** Gives up to {@code amount} to colour {@code c}'s takers, never back to where it came in ({@code from}). */
    private int deliver(Level level, WireColour c, int amount, Direction from, boolean simulate, @Nullable IEnergyStorage sourcePort) {
        List<WireGrid.End> ends = ends(level, c);
        if (ends.isEmpty() || amount <= 0) return 0;
        int left = amount;
        int start = Math.floorMod(turn[c.ordinal()], ends.size());
        for (int i = 0; i < ends.size() && left > 0; i++) {
            WireGrid.End e = ends.get((start + i) % ends.size());
            if (e.side() == from && e.wire().equals(be.getBlockPos())) continue;
            IEnergyStorage to = far(level, e);
            if (to == null || !to.canReceive()) continue;
            int accepted = sourcePort == null ? to.receiveEnergy(left, simulate)
                    : PowerTransfer.pull(sourcePort, to, left);
            left -= accepted;
            // A second simulated target can be another view of this same store.
            if (simulate && accepted > 0) break;
            if (!simulate && accepted > 0 && WorkEvidence.sample(level.getGameTime(), lastCredit)) {
                var source = be.getBlockPos().relative(from);
                if (source.distSqr(e.block()) >= 64) {
                    lastCredit = level.getGameTime();
                    WorkEvidence.span(level, source, e.block());
                }
            }
        }
        if (!simulate) turn[c.ordinal()]++;
        return amount - left;
    }

    private List<WireGrid.End> ends(Level level, WireColour c) {
        int i = c.ordinal();
        WireGrid.Net net = nets[i];
        if (net == null || net.stale()) {
            nets[i] = net = WireGrid.walk(level, be.getBlockPos(), c);
            far.clear();   // ends may have left the network; NeoForge holds the dropped caches weakly
        }
        return net.inserts;
    }

    /** The storage on this tile's side {@code d}. */
    private @Nullable IEnergyStorage own(Level level, Direction d) {
        if (!(level instanceof ServerLevel server)) return neighbour(level, be.getBlockPos(), d);
        BlockCapabilityCache<IEnergyStorage, Direction> cache = own[d.get3DDataValue()];
        if (cache == null) {
            cache = cacheAt(server, be.getBlockPos().relative(d), d.getOpposite());
            own[d.get3DDataValue()] = cache;
        }
        return cache.getCapability();
    }

    /** The storage at a network end, possibly on another tile. */
    private @Nullable IEnergyStorage far(Level level, WireGrid.End e) {
        if (!(level instanceof ServerLevel server)) return neighbour(level, e.wire(), e.side());
        BlockCapabilityCache<IEnergyStorage, Direction> cache = far.get(e);
        if (cache == null) {
            cache = cacheAt(server, e.block(), e.side().getOpposite());
            far.put(e, cache);
        }
        return cache.getCapability();
    }

    private BlockCapabilityCache<IEnergyStorage, Direction> cacheAt(ServerLevel level, BlockPos pos, Direction side) {
        return BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, pos, side, () -> !be.isRemoved(),
                () -> {});
    }

    private static @Nullable IEnergyStorage neighbour(Level level, BlockPos wire, Direction side) {
        BlockPos n = wire.relative(side);
        return level.isLoaded(n) ? level.getCapability(Capabilities.EnergyStorage.BLOCK, n, side.getOpposite()) : null;
    }

    /** A block pushing FE in on one side: each colour that takes energy there passes it on, up to its rate. */
    private final class Face implements IEnergyStorage {
        private final Direction side;

        Face(Direction side) { this.side = side; }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            Level level = be.getLevel();
            if (be.isRemoved() || level == null || level.isClientSide || amount <= 0 || breaker(level)) return 0;
            WireLook look = be.look();
            int taken = 0;
            for (WireColour c : WireColour.values()) {
                if (taken >= amount) break;
                if (!look.toBlock(c, side) || !be.mode(c, side).extracts()) continue;
                int sent = deliver(level, c, Math.min(amount - taken, budget(level, c, side)), side, simulate, null);
                if (simulate && sent > 0) break;
                if (!simulate) spend(c, side, sent);
                taken += sent;
            }
            return taken;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) { return 0; }

        @Override
        public int getEnergyStored() { return 0; }

        @Override
        public int getMaxEnergyStored() { return 0; }

        @Override
        public boolean canExtract() { return false; }

        @Override
        public boolean canReceive() { return true; }
    }
}
