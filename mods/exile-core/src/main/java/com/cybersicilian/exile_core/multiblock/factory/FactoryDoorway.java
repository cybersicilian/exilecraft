package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.factory.FactoryLayout;
import com.cybersicilian.exile.rules.multiblock.Facing;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Face;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Link;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPlots.Plot;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.phys.Vec3;

/**
 * The factory's doorway: a see-through portal (Exile Core's {@link SeeThroughPortals}, so Immersive Portals today)
 * from the building's door, in the middle of its front wall, to the room's door, both ways. Look in and you see the
 * room; walk in and you are inside, turned so the room's door is behind you. Without a portal mod, using the
 * controller takes you in, and walking into the room's door takes you out (as it does whenever the door is closed:
 * the building broke while you were inside).
 */
final class FactoryDoorway {
    private FactoryDoorway() {}

    static final String TAG = "exile_core:factory_door";

    /** Opens both ways; returns the portals' ids, or none without a portal mod or when it fails. */
    static List<UUID> open(ServerLevel outside, List<BlockPos> doorCells, Direction front, ServerLevel factory, Plot plot) {
        SeeThroughPortals portals = SeeThroughPortals.get().orElse(null);
        if (portals == null || doorCells.isEmpty() || front.getAxis().isVertical()) return List.of();
        BlockPos bottom = doorCells.stream().min(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
        Vec3 center = new Vec3(bottom.getX() + 0.5, bottom.getY() + 1.0, bottom.getZ() + 0.5);
        // The front (axisW x axisH) faces out of the building, the side you walk in from.
        Vec3 w = new Vec3(front.getStepZ(), 0, -front.getStepX());
        Face face = new Face(center, w, new Vec3(0, 1, 0), 1, 2, null);
        Turn turn = Turn.yaw(FactoryLayout.yawQuarterTurns(Facing.valueOf(front.name())));
        try {
            return portals.open(new Link(outside, face, factory.dimension(), inside(plot), turn, true, true, TAG, List.of()));
        } catch (RuntimeException e) {
            ExileCore.LOGGER.error("Factory {}: couldn't open the doorway; use the controller to go in", plot.number, e);
            return List.of();
        }
    }

    static void close(ServerLevel outside, List<UUID> ids) {
        SeeThroughPortals.get().ifPresent(p -> ids.forEach(id -> p.close(outside, id)));
    }

    /** The middle of the room's doorway at the wall's middle: where the doorway lets you in. */
    static Vec3 inside(Plot plot) {
        BlockPos in = FactoryInterior.door(plot).get(0);
        return new Vec3(in.getX() + 0.5, in.getY() + 1.0, in.getZ() + 0.5);
    }

    /** Where a closed door lets you out: two blocks out from the building's door, on its floor. */
    static BlockPos exit(List<BlockPos> doorCells, Direction front) {
        BlockPos bottom = doorCells.stream().min(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
        return bottom.relative(front, 2);
    }

    /** Takes a player into the room, a step in from its door, facing in (north). */
    static void enter(ServerPlayer player, ServerLevel factory, Plot plot) {
        BlockPos in = FactoryInterior.door(plot).get(0).north();
        player.teleportTo(factory, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, Set.<RelativeMovement>of(), 180f, 0f);
    }

    /** Takes a player out of a room whose door is closed: outside the building, or to where they respawn. */
    static void leave(ServerPlayer player, Plot plot) {
        var server = player.getServer();
        if (server == null) return;
        ServerLevel to = plot.anchorDim() == null ? null : server.getLevel(plot.anchorDim());
        BlockPos at = plot.exit();
        if (to == null || at == null) {
            to = server.getLevel(player.getRespawnDimension());
            at = player.getRespawnPosition();
            if (to == null) to = server.overworld();
            if (at == null) at = to.getSharedSpawnPos();
        }
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.<RelativeMovement>of(), player.getYRot(), 0f);
    }
}
