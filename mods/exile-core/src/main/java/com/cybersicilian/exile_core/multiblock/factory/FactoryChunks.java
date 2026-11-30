package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPlots.Plot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.world.chunk.TicketController;

/**
 * Keeps a factory's room loaded exactly while its building is: the controller adds the room's chunks when it forms
 * or loads and drops them when it unloads or breaks. This is not a chunk loader (those are towns and Outpost Deeds
 * only): the inside runs only when the outside does, as Factorissimo's do. Tickets are never trusted across a
 * restart; each building asks again as it loads.
 */
final class FactoryChunks {
    private FactoryChunks() {}

    static final TicketController TICKETS = new TicketController(
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "factory_rooms"),
            (level, helper) -> java.util.List.copyOf(helper.getBlockTickets().keySet()).forEach(owner -> helper.removeAllTickets(owner)));

    /** Adds or drops the tickets for every chunk the plot's walls touch. */
    static void hold(ServerLevel factory, Plot plot, boolean add) {
        BlockPos min = plot.interiorMin().offset(-1, -1, -1), max = plot.interiorMax().offset(1, 1, 1);
        BlockPos owner = FactoryPlots.block(plot.origin());
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) TICKETS.forceChunk(factory, owner, cx, cz, add, true);
        }
    }
}
