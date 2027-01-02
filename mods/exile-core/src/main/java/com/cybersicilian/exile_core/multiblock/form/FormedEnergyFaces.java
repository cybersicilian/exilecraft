package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Energy faces on formed machines' cells (#2332), the FE twin of {@link FormedItemFaces}: wires, cables and Create
 * Crafts & Additions' connectors reach a formed machine's power part. One provider answers for every formed cell: it
 * finds the cell's machine and part and asks the {@link Face} its behaviour registered; null where the behaviour has
 * none, so other providers still answer. {@link Charge} is the usual face: FE kept in the machine's own data. Server
 * side only.
 */
public final class FormedEnergyFaces {
    /** A machine's energy face at one of its parts, or null where that part has none. Read the machine's data fresh. */
    @FunctionalInterface
    public interface Face {
        @Nullable IEnergyStorage at(FormedMasterBlockEntity m, ServerLevel level, String part);
    }

    private static final Map<FormedBehaviour, Face> FACES = new ConcurrentHashMap<>();

    private FormedEnergyFaces() {}

    /** Gives {@code behaviour}'s machines energy faces; call at common setup. */
    public static void register(FormedBehaviour behaviour, Face face) {
        FACES.put(behaviour, face);
    }

    /** Registers the provider on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void capabilities(RegisterCapabilitiesEvent e) {
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FormRegistry.PART_BE.get(), (be, side) -> routed(be,side));
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FormRegistry.MASTER_BE.get(), (be, side) ->
                    FormedConnection.external(be.getLevel(),be.getBlockPos()) ? at(be.getLevel(),be.getBlockPos()) : null);
        }
    }

    @Nullable
    private static IEnergyStorage routed(FormedPartBlockEntity be, net.minecraft.core.Direction side) {
        var level=be.getLevel();
        if (MachineFrame.staged(be.getBlockState())) return NativeAccess.energy(be,side);
        if (!(be.getBlockState().getBlock() instanceof FrameSocket))
            return FormedConnection.external(level,be.getBlockPos()) ? at(level,be.getBlockPos()) : null;
        var port=FramePort.resolve(level,be.getBlockPos(),side,FrameSocket.Role.RECEIVER,FrameSocket.Role.GENERATOR);
        if (port==null) return null;
        var handler=at(level,port.target());
        return handler==null ? null : new LivePorts.Energy(new LivePorts.Bound<>(handler,port::open), port.rates());
    }

    @Nullable
    static IEnergyStorage at(@Nullable Level level, BlockPos pos) {
        var link = FormedConnection.at(level, pos);
        if (link == null) return null;
        Face face = FACES.get(link.behaviour());
        var handler = face == null ? null : face.at(link.master(), link.level(), link.part());
        return handler == null ? null : new LivePorts.Energy(new LivePorts.Bound<>(handler, link::open), link.master().governor());
    }

    /**
     * FE kept in a formed machine's data under {@code key}, up to {@code capacity}: it only receives, at most
     * {@code maxIn} a call, and the behaviour spends it with {@link #spend}. Saved with the machine.
     */
    public record Charge(FormedMachine m, String key, int capacity, int maxIn) implements IEnergyStorage {
        public static int stored(FormedMachine m, String key) {
            return Math.max(0, m.data().getInt(key));
        }

        /** Spends {@code fe} if the charge covers it; false (and nothing spent) when it doesn't. */
        public static boolean spend(FormedMachine m, String key, int fe) {
            int have = stored(m, key);
            if (have < fe) return false;
            m.data().putInt(key, have - fe);
            m.changed();
            return true;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int have = stored(m, key);
            int take = Math.max(0, Math.min(Math.min(toReceive, maxIn), capacity() - have));
            if (!simulate && take > 0) {
                m.data().putInt(key, have + take);
                m.changed();
            }
            return take;
        }

        @Override public int extractEnergy(int toExtract, boolean simulate) { return 0; }

        @Override public int getEnergyStored() { return stored(m, key); }

        public int capacity() { return RackBanks.energyLimit(m,capacity); }
        @Override public int getMaxEnergyStored() { return Math.max(stored(m,key),capacity()); }

        @Override public boolean canExtract() { return false; }

        @Override public boolean canReceive() { return true; }
    }
}
