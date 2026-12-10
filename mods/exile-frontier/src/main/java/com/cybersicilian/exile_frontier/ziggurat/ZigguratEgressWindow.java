package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Face;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Link;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The lit Egress Stone as a window onto the ziggurat's foot (#1577, docs/ziggurat.md): when a floor is cleared, a
 * doorway one wide and two high stands on its stone, facing the reward chest (south), and shows the Sands from the
 * spot outside the gate where the party will be put out, looking away from the ziggurat ({@link Turn#YAW_180}). Step
 * onto the stone and through it and you are at the foot; the window then runs {@code /exile_frontier ziggurat egress
 * <id>} as you, which is the same as using the lit stone: the rest of the party is put out and the ziggurat is spent.
 * The window is one-way (nothing comes back in) and closes when the stone goes dark, when the ziggurat is spent and
 * when it collapses. Without a see-through portal mod ({@link SeeThroughPortals#get()} empty) nothing opens, and the
 * stone's use is the way out, as before.
 */
final class ZigguratEgressWindow {
    static final String TAG = "exile_frontier:ziggurat_egress";

    private ZigguratEgressWindow() {
    }

    /** Opens the window on a floor's lit stone (closing any other this ziggurat has open). */
    static void open(ServerLevel level, Ziggurat zg, int floor) {
        close(level, zg);
        SeeThroughPortals portals = SeeThroughPortals.get().orElse(null);
        if (portals == null) {
            return;
        }
        BlockPos stone = zg.egress(floor);
        BlockPos foot = zg.foot();
        int ground = Math.max(foot.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, foot.getX(), foot.getZ()));
        try {
            zg.egressWindow.addAll(portals.open(new Link(level,
                    Face.wall(new Vec3(stone.getX() + 0.5, stone.getY() + 2.0, stone.getZ() + 0.5), Direction.SOUTH, 1, 2),
                    level.dimension(), new Vec3(foot.getX() + 0.5, ground + 1.0, foot.getZ() + 0.5), Turn.YAW_180,
                    false, false, TAG, List.of("exile_frontier ziggurat egress " + zg.id()))));
        } catch (RuntimeException e) {
            ExileFrontier.LOG.error("Couldn't open ziggurat {}'s Egress window; its stone still takes the party out",
                    zg.id(), e);
        }
    }

    /** Closes the window this ziggurat has open, if any. */
    static void close(ServerLevel level, Ziggurat zg) {
        if (zg.egressWindow.isEmpty()) {
            return;
        }
        SeeThroughPortals.get().ifPresent(portals -> zg.egressWindow.forEach(id -> portals.close(level, id)));
        zg.egressWindow.clear();
    }
}
