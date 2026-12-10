package com.cybersicilian.exile.compat.minetorio;

import com.cybersicilian.exile_core.api.RepairCrews;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * MineTorio's construction robots as a repair crew (#1911): a block a biter fells leaves a MineTorio ghost, which a
 * roboport sends a robot to rebuild, promising the ghost to it first. A promised ghost is a spot the robots have taken,
 * so the town's menders leave it; a mender that takes a ghost's spot first promises the ghost itself, so no robot is
 * sent while it fetches the block. Whoever sets the block, the other finds it standing and strikes the spot off.
 * Registered by {@link #install} when Exile Core and MineTorio both load (checked in {@code ExileCompat}).
 */
public final class RobotRepairs implements RepairCrews.Crew {
    private RobotRepairs() {}

    public static void install() {
        RepairCrews.register(new RobotRepairs());
    }

    @Override
    public boolean claimed(ServerLevel level, BlockPos pos) {
        // A ghost that wants no robot now, though it still names a block to build, has been promised to one.
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof GhostBlockEntity g && !g.isPart()
                && !g.target().isAir() && !g.wantsRobot(level.getGameTime());
    }

    @Override
    public void hold(ServerLevel level, BlockPos pos, long until) {
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof GhostBlockEntity g) g.promise(until);
    }
}
