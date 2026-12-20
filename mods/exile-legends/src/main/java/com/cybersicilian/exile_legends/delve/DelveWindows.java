package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Face;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Link;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The delve's doorway as an Exile Portals window (#2344, docs/emergent-dungeons.md § Calls 2). When a player comes
 * within {@link #NEAR} blocks of a site's mouth, a doorway arch in the delve's own masonry stands {@link #AHEAD}
 * blocks north of the hatch, its opening facing north, and a window in it shows the delve's threshold: walk south
 * through the arch and you are inside at the entrance, facing in, as the hatch puts you. Inside, the entrance's north
 * wall has a doorway niche holding the window's way back: walk north into it and you are out through the arch. The
 * plot is built before the window opens, so nothing is ever seen half laid. Without a see-through portal mod
 * ({@link SeeThroughPortals#get()} empty) the shell still stands and the hatch is the way in; the hatch and the
 * sneak-use ways in and out stay either way (a broken arch never shuts a delve). Opening is idempotent in Exile
 * Portals (the same opening returns the window already there), so a restart simply opens it again.
 */
final class DelveWindows {
    static final String TAG = "exile_legends:delve_door";
    /** Ticks between looks; how near (blocks, flat) a player must be for the window to open; the arch's offset. */
    private static final int EVERY = 40, NEAR = 32;
    /** How far north of the hatch the doorway stands. */
    static final int AHEAD = 3;
    /** Sites whose window is open this session (Exile Portals keeps the window itself with the world). */
    private static final Set<Integer> OPEN = new HashSet<>();

    private DelveWindows() {}

    /** Opens the window of every delve with a mouth a player stands near. */
    static void look(ServerLevel overworld) {
        if (overworld.getGameTime() % EVERY != 0 || overworld.players().isEmpty()) return;
        SeeThroughPortals portals = SeeThroughPortals.get().orElse(null);
        DelveData data = DelveData.get(overworld.getServer());
        if (!data.planned()) return;
        for (DelvePlanned p : data.delves()) {
            if (OPEN.contains(p.site())) continue;
            Optional<BlockPos> mouth = data.mouth(p.site());
            if (mouth.isEmpty() || !near(overworld, mouth.get())) continue;
            if (portals == null) {
                ensureShell(overworld, data, p, mouth.get());
                continue;
            }
            if (open(overworld, portals, data, p, mouth.get())) OPEN.add(p.site());
        }
    }

    /** Forgets the session's open windows (a new server, or a world closed). */
    static void forget() {
        OPEN.clear();
    }

    private static boolean near(ServerLevel level, BlockPos at) {
        for (ServerPlayer pl : level.players()) {
            double dx = pl.getX() - at.getX(), dz = pl.getZ() - at.getZ();
            if (dx * dx + dz * dz <= NEAR * NEAR) return true;
        }
        return false;
    }

    private static boolean open(ServerLevel overworld, SeeThroughPortals portals, DelveData data, DelvePlanned p,
                                BlockPos mouth) {
        MinecraftServer server = overworld.getServer();
        ServerLevel interior = server.getLevel(DelvePlots.DIMENSION);
        Optional<DelveLayout> layout = DelvePlots.layout(server, p.site());
        if (interior == null || layout.isEmpty()) return false;
        BlockPos origin = DelvePlots.origin(data.plot(p.site()).getAsInt());
        if (!data.built(p.site())) {
            DelveBuilder.build(interior, origin, p, layout.get());
            data.build(p.site());
        }
        DelvePalette palette = DelvePalette.of(p.delve().shell(), p.delve().style());
        BlockPos door = ensureShell(overworld, data, p, mouth);
        DelveLayout.Cell e = layout.get().entrance();
        BlockPos niche = origin.offset(e.x(), e.y(), e.z() - 1);
        niche(interior, niche, palette);
        try {
            List<?> ids = portals.open(new Link(overworld,
                    Face.wall(new Vec3(door.getX() + 0.5, door.getY() + 1.0, door.getZ() + 0.5), Direction.NORTH, 1, 2),
                    DelvePlots.DIMENSION, new Vec3(niche.getX() + 0.5, niche.getY() + 1.0, niche.getZ() + 0.5),
                    Turn.NONE, true, true, TAG, List.of()));
            return !ids.isEmpty();
        } catch (RuntimeException ex) {
            ExileLegends.LOG.error("Couldn't open delve {}'s doorway window; its hatch still goes in", p.site(), ex);
            return true;   // don't retry every two seconds; the hatch works
        }
    }

    /** Raises the surface shell once, independently of whether portal integration is installed. */
    private static BlockPos ensureShell(ServerLevel level, DelveData data, DelvePlanned planned, BlockPos mouth) {
        return data.door(planned.site()).orElseGet(() -> {
            DelvePalette palette = DelvePalette.of(planned.delve().shell(), planned.delve().style());
            BlockPos door = arch(level, mouth, palette);
            DelveShells.raise(level, door, planned, palette);
            data.door(planned.site(), door);
            return door;
        });
    }

    /**
     * Raises the doorway arch {@link #AHEAD} blocks north of the mouth: two posts and a lintel in the delve's pillar
     * and wall blocks round a one-wide, two-high opening, on solid ground. Returns the opening's lower cell.
     */
    private static BlockPos arch(ServerLevel level, BlockPos mouth, DelvePalette palette) {
        BlockPos air = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                new BlockPos(mouth.getX(), 0, mouth.getZ() - AHEAD));
        BlockState post = palette.pillar().defaultBlockState(), lintel = palette.wall().defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            BlockPos under = air.offset(dx, -1, 0);
            if (!level.getBlockState(under).isSolid() || !level.getFluidState(under).isEmpty()) {
                level.setBlockAndUpdate(under, palette.floor().defaultBlockState());
            }
            level.setBlockAndUpdate(air.offset(dx, 2, 0), lintel);
            for (int dy = 0; dy <= 1; dy++) {
                level.setBlockAndUpdate(air.offset(dx, dy, 0), dx == 0 ? Blocks.AIR.defaultBlockState() : post);
            }
        }
        return air.immutable();
    }

    /** Opens the entrance's north wall into a one-deep, two-high niche, backed with the delve's wall. */
    private static void niche(ServerLevel level, BlockPos niche, DelvePalette palette) {
        BlockState back = palette.wall().defaultBlockState();
        for (int dy = 0; dy <= 1; dy++) {
            level.setBlockAndUpdate(niche.above(dy), Blocks.AIR.defaultBlockState());
            if (level.getBlockState(niche.above(dy).north()).isAir()) level.setBlockAndUpdate(niche.above(dy).north(), back);
        }
    }
}
