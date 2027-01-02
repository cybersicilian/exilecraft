package com.cybersicilian.exile_core.infinity;

import com.simibubi.create.api.contraption.train.PortalTrackProvider;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Use Create's own graph edge and track placement. Only a live, paired throat has an exit. */
public final class ManifoldRail {
    private ManifoldRail() {}

    public static PortalTrackProvider.Exit exit(ServerLevel level, BlockFace entrance) {
        var other = DimensionalManifold.destination(level, entrance.getConnectedPos());
        if (other == null || !(other.level() instanceof ServerLevel target)) return null;
        var gate = DimensionalManifold.rail(other);
        var side = Direction.from2DDataValue(other.rotation());
        return new PortalTrackProvider.Exit(target, new BlockFace(gate.relative(side), side.getOpposite()));
    }
}
