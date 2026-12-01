package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Circumnavigation over the south pole: a player who sails, swims or flies past the rim of the world (the pole, in
 * the middle of the Boundary Seas) comes back in on the opposite bearing, as far short of the rim as they went past
 * it, at the same height, still moving with the same heading on the map, which now points toward the Foundry (a
 * relative teleport keeps their speed and facing). That is sailing over a pole: due south on one meridian, then due
 * north up the opposite one. A boat or mount goes with its riders, and the client that steers it is told where it
 * went. While a player is within {@link #AHEAD} blocks of the pole, the water across it is loaded ahead, so the
 * crossing never waits on new chunks. Other things that drift over the line drift on into open sea; vanilla's border
 * stands well past it.
 */
public final class SeaWrap {
    /** Blocks from the edge at which the far side is loaded ahead. */
    private static final int AHEAD = 96;
    private static final TicketType<ChunkPos> FAR_SIDE =
            TicketType.create("exile_boundary_sea", Comparator.comparingLong(ChunkPos::toLong), 100);

    private SeaWrap() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD) {
            return;
        }
        BoundarySea sea = RingInstaller.sea();
        if (!sea.on()) {
            return;
        }
        Entity moved = player.getRootVehicle();
        double[] shift = sea.wrap(moved.getX(), moved.getZ());
        if (shift[0] != 0 || shift[1] != 0) {
            carry(player.serverLevel(), moved, shift[0], shift[1]);
        } else if (player.tickCount % 20 == 0) {
            loadAhead(player.serverLevel(), sea, moved.getX(), moved.getZ());
        }
    }

    private static void carry(ServerLevel level, Entity moved, double dx, double dz) {
        ChunkPos to = new ChunkPos((int) Math.floor(moved.getX() + dx) >> 4, (int) Math.floor(moved.getZ() + dz) >> 4);
        level.getChunk(to.x, to.z); // loaded ahead as a rule; a sprint across a corner may still need it now
        if (moved instanceof ServerPlayer p) {
            p.connection.teleport(dx, 0, dz, 0, 0, RelativeMovement.ALL);
            level.getChunkSource().move(p);
            return;
        }
        moved.teleportTo(level, moved.getX() + dx, moved.getY(), moved.getZ() + dz, Set.of(), moved.getYRot(),
                moved.getXRot());
        for (Entity rider : moved.getIndirectPassengers()) {
            if (rider instanceof ServerPlayer p) {
                p.connection.send(new ClientboundMoveVehiclePacket(moved));
                level.getChunkSource().move(p);
            }
        }
    }

    private static void loadAhead(ServerLevel level, BoundarySea sea, double x, double z) {
        double[] far = sea.across(x, z, AHEAD);
        if (far != null) {
            ticket(level, far[0], far[1]);
        }
    }

    private static void ticket(ServerLevel level, double x, double z) {
        ChunkPos at = new ChunkPos((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        level.getChunkSource().addRegionTicket(FAR_SIDE, at, 2, at);
    }
}
