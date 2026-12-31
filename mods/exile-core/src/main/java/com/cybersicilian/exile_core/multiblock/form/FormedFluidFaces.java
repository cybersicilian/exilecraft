package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Fluid faces on formed machines' cells (#2341), the fluid twin of {@link FormedItemFaces} and {@link FormedEnergyFaces}:
 * pipes, pumps, hoses and a bucket in the hand reach a formed machine's valves without a kept tank in the frame. One
 * provider answers for every formed cell: it finds the cell's machine and part and asks the {@link Face} its behaviour
 * registered; null where the behaviour has none, so other providers still answer. {@link Tank} is the usual face: one
 * fluid kept in the machine's own data. Server side only.
 */
public final class FormedFluidFaces {
    /** A machine's fluid face at one of its parts, or null where that part has none. Read the machine's data fresh. */
    @FunctionalInterface
    public interface Face {
        @Nullable IFluidHandler at(FormedMasterBlockEntity m, ServerLevel level, String part);
    }

    private static final Map<FormedBehaviour, Face> FACES = new ConcurrentHashMap<>();

    private FormedFluidFaces() {}

    /** Gives {@code behaviour}'s machines fluid faces; call at common setup. */
    public static void register(FormedBehaviour behaviour, Face face) {
        FACES.put(behaviour, face);
    }

    /** Registers the provider on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void capabilities(RegisterCapabilitiesEvent e) {
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FormRegistry.PART_BE.get(), (be, side) -> routed(be,side));
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FormRegistry.MASTER_BE.get(), (be, side) ->
                    FormedConnection.external(be.getLevel(),be.getBlockPos()) ? at(be.getLevel(),be.getBlockPos()) : null);
        }
    }

    @Nullable
    private static IFluidHandler routed(FormedPartBlockEntity be, net.minecraft.core.Direction side) {
        var level=be.getLevel();
        if (MachineFrame.staged(be.getBlockState())) return NativeAccess.fluids(be,side);
        if (!(be.getBlockState().getBlock() instanceof FrameSocket))
            return FormedConnection.external(level,be.getBlockPos()) ? at(level,be.getBlockPos()) : null;
        var port=FramePort.resolve(level,be.getBlockPos(),side,FrameSocket.Role.FLUID,FrameSocket.Role.DRAIN);
        if (port==null) return null;
        var handler=port.fluids();
        return handler==null ? null : new LivePorts.Fluids(new LivePorts.Bound<>(handler,port::open), port.rates());
    }

    @Nullable
    static IFluidHandler at(@Nullable Level level, BlockPos pos) {
        var link = FormedConnection.at(level, pos);
        if (link == null) return null;
        Face face = FACES.get(link.behaviour());
        var handler = face == null ? null : face.at(link.master(), link.level(), link.part());
        return handler == null ? null : new LivePorts.Fluids(new LivePorts.Bound<>(handler, link::open), link.master().governor());
    }

    /** Which way a {@link Tank} lets fluid through its face. */
    public enum Way {
        /** Pipes and buckets fill it; the behaviour drains it ({@link Tank#use}). */
        IN,
        /** The behaviour fills it ({@link Tank#put}); pipes and buckets drain it. */
        OUT,
        /** Both. */
        BOTH;

        boolean fills() { return this != OUT; }

        boolean drains() { return this != IN; }
    }

    /**
     * One fluid kept in a formed machine's data under {@code key}, up to {@code capacity} mB, taking only fluids
     * {@code accepts} passes, open to pipes the {@link Way} given. Saved with the machine; one fluid at a time.
     */
    public record Tank(FormedMachine m, String key, int capacity, Predicate<Fluid> accepts, Way way) implements IFluidHandler {
        /** What is held under {@code key}. */
        public static FluidStack held(FormedMachine m, String key) {
            CompoundTag t = m.data().getCompound(key);
            return t.isEmpty() ? FluidStack.EMPTY : FluidStack.parseOptional(m.level().registryAccess(), t);
        }

        static void set(FormedMachine m, String key, FluidStack stack) {
            if (stack.isEmpty()) m.data().remove(key);
            else m.data().put(key, stack.save(m.level().registryAccess()));
            m.changed();
        }

        /** The behaviour takes up to {@code mb} out, whatever the way; returns what it took. */
        public static FluidStack use(FormedMachine m, String key, int mb) {
            FluidStack have = held(m, key);
            int take = Math.min(Math.max(0, mb), have.getAmount());
            if (take <= 0) return FluidStack.EMPTY;
            set(m, key, have.copyWithAmount(have.getAmount() - take));
            return have.copyWithAmount(take);
        }

        /** The behaviour puts {@code stack} in, whatever the way, up to {@code capacity}; returns how much went in. */
        public static int put(FormedMachine m, String key, int capacity, FluidStack stack) {
            FluidStack have = held(m, key);
            if (stack.isEmpty() || (!have.isEmpty() && !FluidStack.isSameFluidSameComponents(have, stack))) return 0;
            int add = Math.min(stack.getAmount(), capacity - have.getAmount());
            if (add <= 0) return 0;
            set(m, key, stack.copyWithAmount(have.getAmount() + add));
            return add;
        }

        @Override public int getTanks() { return 1; }

        @Override public FluidStack getFluidInTank(int tank) { return held(m, key); }

        @Override public int getTankCapacity(int tank) { return capacity; }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && !stack.isEmpty() && accepts.test(stack.getFluid());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!way.fills() || !isFluidValid(0, resource)) return 0;
            FluidStack have = held(m, key);
            if (!have.isEmpty() && !FluidStack.isSameFluidSameComponents(have, resource)) return 0;
            int add = Math.min(resource.getAmount(), capacity - have.getAmount());
            if (add <= 0) return 0;
            if (action.execute()) set(m, key, resource.copyWithAmount(have.getAmount() + add));
            return add;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            FluidStack have = held(m, key);
            if (resource.isEmpty() || !FluidStack.isSameFluidSameComponents(have, resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!way.drains()) return FluidStack.EMPTY;
            FluidStack have = held(m, key);
            int take = Math.min(Math.max(0, maxDrain), have.getAmount());
            if (take <= 0) return FluidStack.EMPTY;
            if (action.execute()) set(m, key, have.copyWithAmount(have.getAmount() - take));
            return have.copyWithAmount(take);
        }
    }
}
