package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * AE2's quantum link and spatial IO run on laser power only (docs/progression/design-calls-laser-power.md call 3,
 * #1104): an Enderic Laser aimed at the block fills its {@link BeamCharge}, and the ME grid no longer pays. The quantum
 * link draws {@link LaserPower#QUANTUM_LINK_FE_PER_TICK} while linked; a spatial transfer draws AE2's own cost in FE.
 * The gates themselves are mixins in {@code mixin/compat/ae2}; this registers the beam sinks.
 */
public final class Ae2Beams {
    /** The quantum link chamber, the ring's centre: the block the beam is aimed at. */
    public static final ResourceLocation QUANTUM_LINK = ResourceLocation.fromNamespaceAndPath("ae2", "quantum_link");
    public static final ResourceLocation SPATIAL_IO_PORT = ResourceLocation.fromNamespaceAndPath("ae2", "spatial_io_port");

    private Ae2Beams() {}

    public static void init(IEventBus game) {
        BeamCharge.register();
        game.addListener((ServerAboutToStartEvent e) -> registerSinks());
    }

    private static void registerSinks() {
        sink(QUANTUM_LINK, LaserPower.buffer(LaserPower.QUANTUM_LINK_FE_PER_TICK));
        sink(SPATIAL_IO_PORT, LaserPower.SPATIAL_CHARGE_FE);
    }

    private static void sink(ResourceLocation id, long capacity) {
        Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        if (block == null) {
            ExileCore.LOGGER.warn("Beam charge: no block {}", id);
            return;
        }
        BeamCharge.registerSink(block, capacity);
    }
}
