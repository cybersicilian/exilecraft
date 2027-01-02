package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** NativeFrames.prepare already rejects an ambiguous owner and an occupied edge.
 * Both space docks additionally need the measured two-cell approach. Never ray
 * cast into an aircraft, place a payload, open a silo or change launch controls. */
final class StagingDeck {
    private StagingDeck() {}

    static boolean permits(ServerLevel level,NativeFrames.Fit fit,BlockPos at,Direction side) {
        String owner=fit.layout().drawing().block();
        if (!"celestech:rocket_shipyard".equals(owner) && !"celestech:launch_platform".equals(owner)) return true;
        if (!side.getAxis().isHorizontal() || !fit.layout().sockets().contains(at.subtract(fit.at()))) return false;
        if (!FrameSocket.clear(level,at,side)) return false;
        var aisle=at.relative(side,2);
        // This is a placement rule. Live logistics may occupy the aisle after installation.
        return !level.isOutsideBuildHeight(aisle) && level.hasChunkAt(aisle)
                && level.getBlockState(aisle).getCollisionShape(level,aisle).isEmpty();
    }
}
