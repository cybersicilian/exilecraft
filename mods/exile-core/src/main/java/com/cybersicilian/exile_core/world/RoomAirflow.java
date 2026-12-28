package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomClimate.Effects;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.Ventilation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;

/** Follow open faces, never a whole house scan or a neighbouring room's traits. No chunk tickets. */
final class RoomAirflow {
    private static final int CELL_BUDGET = 8192;
    private static final int PROBE_BUDGET = 32;
    private static final int OUTSIDE = -1, BLOCKED = -2;

    private RoomAirflow() {}

    static boolean window(BlockState state) {
        if (state.getBlock().getStateDefinition().getProperty("windowstate") != null) return true;
        if (!state.hasProperty(BlockStateProperties.OPEN)) return false;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_window");
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** Macaw uses a four-state enum, including a locked position. Glass without a latch never vents. */
    static Direction axis(BlockState state) {
        if (!state.getFluidState().isEmpty()) return null;
        var latch = state.getBlock().getStateDefinition().getProperty("windowstate");
        if (latch != null) {
            String name = value(state, latch);
            if (!name.equals("open_left") && !name.equals("open_right") && !name.equals("open")) return null;
        } else {
            if (!state.hasProperty(BlockStateProperties.OPEN) || !state.getValue(BlockStateProperties.OPEN)) return null;
            if (state.getBlock() instanceof TrapDoorBlock) return Direction.UP;
            if (!(state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock || window(state))) return null;
        }
        var facing = state.getBlock().getStateDefinition().getProperty("facing");
        return facing != null && state.getValue(facing) instanceof Direction dir ? dir : null;
    }

    static Effects connect(Level level, RoomScan.Room room, Effects local, Set<Pos> footprint) {
        if (!local.enclosed() || !(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return local;
        if (footprint != null) footprint.addAll(room.interior());
        if (room.doors().isEmpty() && room.windowCells().isEmpty()) return local;
        return new Network(server, footprint).solve(room, local);
    }

    private static Pos pos(BlockPos at) { return new Pos(at.getX(), at.getY(), at.getZ()); }

    private static final class Network {
        final ServerLevel level;
        final LoadedBlockGrid grid;
        final Set<Pos> footprint;
        final List<RoomScan.Room> rooms = new ArrayList<>();
        final Set<BlockPos> used = new HashSet<>();
        final List<Ventilation.Link> links = new ArrayList<>();
        int remaining = CELL_BUDGET, probes = PROBE_BUDGET;

        Network(ServerLevel level, Set<Pos> footprint) {
            this.level = level;
            this.grid = new LoadedBlockGrid(level);
            this.footprint = footprint;
        }

        Effects solve(RoomScan.Room first, Effects local) {
            rooms.add(first);
            var nodes = new ArrayList<Ventilation.Room>();
            for (int i = 0; i < rooms.size(); i++) {
                RoomScan.Room room = rooms.get(i);
                int outside = 0;
                var sides = EnumSet.noneOf(Direction.class);
                List<Opening> openings = new ArrayList<>();
                collect(room.doors(), openings);
                collect(room.windowCells(), openings);
                openings.sort(Comparator.comparingLong(o -> o.at().asLong()));
                for (Opening opening : openings) {
                    BlockPos at = opening.at();
                    Direction dir = opening.direction();
                    boolean front = room.interior().contains(pos(at.relative(dir)));
                    boolean back = room.interior().contains(pos(at.relative(dir.getOpposite())));
                    if (front == back) continue; // a side wall or both sides in this room
                    if (front) dir = dir.getOpposite();
                    used.add(at);
                    int other = across(at.relative(dir));
                    if (other == OUTSIDE) {
                        outside++;
                        sides.add(dir);
                    } else if (other >= 0 && other != i) links.add(new Ventilation.Link(i, other));
                }
                boolean draft = sides.stream().anyMatch(d -> sides.contains(d.getOpposite()));
                Effects raw = i == 0 ? local : RoomSummaries.localClimate(level, room);
                nodes.add(new Ventilation.Room(raw, outside, draft));
            }
            var mix = Ventilation.solve(nodes, links);
            return mix == Ventilation.Mix.STILL ? local : local.ventilated(mix);
        }

        private record Opening(BlockPos at, Direction direction) {}

        private void collect(List<Pos> cells, List<Opening> openings) {
            for (Pos cell : cells) {
                var at = new BlockPos(cell.x(), cell.y(), cell.z());
                if (used.contains(at) || !LoadedBlockGrid.ready(level, at)) continue;
                Direction direction = axis(level.getBlockState(at));
                if (direction != null) openings.add(new Opening(at, direction));
            }
        }

        boolean roofed(Pos p) {
            return LoadedBlockGrid.ready(level, p.x(), p.z())
                    && p.y() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.x(), p.z());
        }

        int across(BlockPos far) {
            Pos p = pos(far);
            if (footprint != null) footprint.add(p);
            if (!LoadedBlockGrid.ready(level, far) || !level.getFluidState(far).isEmpty()) return BLOCKED;
            var kind = grid.kind(p.x(), p.y(), p.z());
            if (kind != BlockGrid.Kind.OPEN && kind != BlockGrid.Kind.LIGHT) return BLOCKED;
            for (int i = 0; i < rooms.size(); i++) if (rooms.get(i).interior().contains(p)) return i;
            if (!roofed(p)) return OUTSIDE;
            if (kind != BlockGrid.Kind.OPEN || rooms.size() >= Ventilation.MAX_ROOMS || remaining <= 0 || probes-- <= 0)
                return BLOCKED;
            RoomScan.Room next = RoomScan.scan(grid, p, Math.min(remaining, RoomScan.DEFAULT_MAX_VOLUME), this::roofed);
            remaining -= next.volume();
            if (footprint != null) footprint.addAll(next.interior());
            if (!next.enclosed()) return BLOCKED;
            // An eave or porch reaches the sky. A missing chunk cannot establish an outdoor opening.
            boolean openSky = false;
            for (Pos door : next.doors()) {
                if (!LoadedBlockGrid.ready(level, door.x(), door.z())) return BLOCKED;
                if (!roofed(door)) openSky = true;
            }
            if (openSky) return OUTSIDE;
            rooms.add(next);
            return rooms.size() - 1;
        }
    }
}
