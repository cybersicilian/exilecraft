package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Connection points for a signal wire. An ordinary host supplies its existing public
 * plate. On a modular body the contacted face itself must carry a paid panel or meter. */
public final class DisplaySources {
    private DisplaySources() {}

    /** Let hosts that skip distant rooms keep their own regular sampling cadence.
     * This does not keep a chunk loaded, wake an inventory or open a player session. */
    private static final Map<Level, Watches> WATCHES = new WeakHashMap<>();
    private static final int LEASE = MachinePlates.REFRESH_TICKS * 3;

    static final class Watches {
        private final Map<BlockPos, Long> until = new HashMap<>();
        private long cleaned = Long.MIN_VALUE;
        void request(BlockPos pos, long now) {
            if (now < cleaned || now >= cleaned + LEASE) {
                until.values().removeIf(t -> t <= now || t > now + LEASE);
                cleaned = now;
            }
            until.put(pos.immutable(), now + LEASE);
        }
        boolean observes(BlockPos pos, long now) {
            var end = until.get(pos);
            return end != null && now < end && now >= end - LEASE;
        }
    }

    static boolean watched(Level level, BlockPos at) {
        if (!(level instanceof ServerLevel)) return false;
        var watches = WATCHES.get(level);
        return watches != null && watches.observes(at, level.getGameTime());
    }

    public static boolean contact(Level level, BlockPos pos, Direction side) {
        if (level.isClientSide || !level.isLoaded(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir()) return false;
        if (state.getBlock() instanceof InfoPanelBlock)
            return state.getValue(InfoPanelBlock.FACING) != side;
        var be = level.getBlockEntity(pos);
        if (be instanceof FormedMasterBlockEntity || be instanceof MachineHost.Hosted) return true;
        if (be instanceof FormedPartBlockEntity part) {
            if (!FormedParts.isFormed(state)) return false;
            var m = FormedParts.loadedMaster(level, pos).orElse(null);
            return m != null && m.frameOffsets().isEmpty() && MachinePlates.of(m.data())
                    .filter(p -> m.controllerPos().offset(p.control()).equals(pos)).isPresent();
        }
        return BlockPlates.plateAt(level, pos).isPresent();
    }

    public static DisplayLinks.Source read(ServerLevel level, BlockPos at, Direction outward) {
        if (!level.isLoaded(at)) return null;
        var be = level.getBlockEntity(at);
        if (be instanceof InfoPanelEntity || be != null && be.isRemoved()) return null;
        try {
            if (be instanceof FormedMasterBlockEntity || be instanceof FormedPartBlockEntity) {
                if (!FormedParts.isFormed(level.getBlockState(at))) return null;
                var m = FormedParts.loadedMaster(level, at).orElse(null);
                if (m == null || m.knownLayout().isEmpty()) return null;
                var origin = m.controllerPos();
                var plate = MachinePlates.of(m.data()).orElse(null);
                String title = m.definition().getNamespace()+".multiblock."+m.definition().getPath();
                if (!m.frameOffsets().isEmpty()) {
                    if (!(be instanceof FormedPartBlockEntity part) || !part.fitted()) return null;
                    var role = part.rack().role(outward);
                    if (role == FrameSocket.Role.METER) {
                        var sample = FrameTelemetry.sample(level, at, outward);
                        if (sample == null) return null;
                        return new DisplayLinks.Source(sample.store(), DisplayReading.meter(title,
                                plate == null ? MachinePlates.era(m) : plate.era(), sample.charge()));
                    }
                    if (role != FrameSocket.Role.PANEL || !FrameSocket.allows(m, at, role, outward)) return null;
                } else if (!at.equals(origin) && (plate == null || !origin.offset(plate.control()).equals(at))) return null;
                return plate == null ? null : new DisplayLinks.Source(origin, DisplayReading.from(
                        title,plate,m.body().state(),m.body().moving(m,level.getGameTime()),
                        BatchClock.period(m.data(),0),BatchClock.started(m.data())));
            }

            // This is a lease for the normal public refresh. Never resolve an operational
            // MachineHost, invoke act(), or copy the private NBT of a remote machine.
            if (be instanceof MachineHost.Hosted) WATCHES.computeIfAbsent(level, key -> new Watches())
                    .request(at, level.getGameTime());
            var plate = BlockPlates.plateAt(level, at).orElse(null);
            return plate == null ? null : new DisplayLinks.Source(at, DisplayReading.from("", plate));
        } catch (IllegalArgumentException invalidPublicReading) {
            return new DisplayLinks.Source(at, null);
        }
    }
}
