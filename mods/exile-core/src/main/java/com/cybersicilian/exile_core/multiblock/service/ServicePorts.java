package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** No local storage, automatic transfers or invented faces. A cached adapter must close as soon
 * as the eye turns away, a chunk unloads or the real port goes away. */
public final class ServicePorts {
    private ServicePorts() {}

    /** Optional direction policy for a host which reverses a port in place.
     * Item and fluid handler interfaces have no general direction query.
     * The host policy is checked before fitting and again on each access.
     */
    public interface Directional {
        boolean puts();
        boolean takes();
    }

    public static void register(RegisterCapabilitiesEvent e, Block[] cores) {
        bind(e, cores, Capabilities.ItemHandler.BLOCK, LivePorts.Items::new);
        bind(e, cores, Capabilities.FluidHandler.BLOCK, LivePorts.Fluids::new);
        bind(e, cores, Capabilities.EnergyStorage.BLOCK, LivePorts.Energy::new);
    }

    private static <T> void bind(RegisterCapabilitiesEvent e, Block[] cores, BlockCapability<T,Direction> type,
                                 Function<Face<T>,T> wrap) {
        e.registerBlock(type, (level, pos, state, be, side) -> {
            if (!(level instanceof ServerLevel server) || side == null || !side.getAxis().isHorizontal()) return null;
            var face = new Face<>(server, pos.immutable(), side, type);
            return face.use(false, port -> true) ? wrap.apply(face) : null;
        }, cores);
    }

    private static final ThreadLocal<Boolean> IN_USE = new ThreadLocal<>();
    private record Face<T>(ServerLevel level, BlockPos pos, Direction side, BlockCapability<T,Direction> type) implements LivePorts.Access<T> {
        @Override public <R> R use(R fallback, Function<T,R> action) {
            if (IN_USE.get() != null) return fallback;
            IN_USE.set(true);
            try {
                var link = ServiceLink.from(level, pos, side);
                if (link == null) return fallback;
                T destination = level.getCapability(type, link.target(), side);
                return destination == null ? fallback : action.apply(destination);
            } finally { IN_USE.remove(); }
        }
    }
}
