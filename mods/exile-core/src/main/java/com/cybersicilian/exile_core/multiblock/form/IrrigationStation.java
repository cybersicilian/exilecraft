package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.world.GrowRooms;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only survey from a sea lantern in the outside wall. Outward points away from the room. */
public final class IrrigationStation {
    private IrrigationStation() {}

    /** False also means that the room or its immediate surroundings are not fully loaded. */
    public static boolean valid(ServerLevel level, BlockPos root, Direction outward) {
        return survey(level, root, outward) != null;
    }

    /** Null means unavailable; no block, inventory, permission, or world state is changed. */
    record Report(String text,int signal) {}
    static Report report(ServerLevel level, BlockPos root, Direction outward, int zone) {
        if (zone<0 || zone>=4) return null;
        Survey s = survey(level, root, outward);
        if (s == null) return null;
        int needed = GrowRoom.lampsNeeded(s.room.floorArea(), GrowRooms.INSTANCE.spec());
        StringBuilder text = new StringBuilder("Grow Room • ").append(s.room.volume()).append(" cells • lamps ")
                .append(s.lamps).append('/').append(needed)
                .append(" across four zones");
        String[] names = {"near left", "near right", "far left", "far right"};
        for (int i = 0; i < names.length; i++) {
            Zone z = s.zones[i];
            text.append("\n").append(names[i]).append("  •  farmland ").append(z.farmland)
                    .append(", dry ").append(z.dry).append(", crops ").append(z.crops)
                    .append(", lit grow lights ").append(z.lamps)
                    .append(", crops needing sky supplement ").append(z.dark)
                    .append(", min block light ").append(z.crops == 0 ? "n/a" : Integer.toString(z.minLight))
                    .append(", open door/window cells ").append(z.openings);
        }
        Zone selected=s.zones[zone];
        int demand=selected.farmland==0?0:(selected.dry*15+selected.farmland-1)/selected.farmland;
        return new Report(text.append("\nSelected bed • ").append(names[zone]).toString(),demand);
    }

    static BlockPos irrigationTarget(ServerLevel level,BlockPos root,Direction outward,int zone) {
        Survey result=survey(level,root,outward);
        return result==null || zone<0 || zone>=4?null:result.driest[zone];
    }

    private static final class Zone {
        int farmland, dry, crops, dark, lamps, openings, minLight = 15;
    }
    private static final class Survey {
        final RoomScan.Room room;
        final Zone[] zones = {new Zone(), new Zone(), new Zone(), new Zone()};
        int lamps;
        final BlockPos[] driest=new BlockPos[4];
        final int[] moisture={7,7,7,7};
        Survey(RoomScan.Room room) { this.room = room; }
    }

    /* Never delegate a block query near an unavailable chunk. Incomplete scans are discarded. */
    private static final class Guard implements BlockGrid {
        final ServerLevel level;
        final LoadedBlockGrid grid;
        boolean missing;
        Guard(ServerLevel level) { this.level = level; this.grid = new LoadedBlockGrid(level); }
        boolean ready(int x, int y, int z) {
            boolean ok = !level.isOutsideBuildHeight(new BlockPos(x, y, z))
                    && LoadedBlockGrid.readyAround(level, new BlockPos(x, y, z), 2);
            if (!ok) missing = true;
            return ok;
        }
        @Override public Kind kind(int x, int y, int z) { return ready(x, y, z) ? grid.kind(x, y, z) : Kind.OPEN; }
        @Override public Step step(int x, int y, int z) { return ready(x, y, z) ? grid.step(x, y, z) : Step.NONE; }
        @Override public boolean unworked(int x, int y, int z) { return ready(x, y, z) && grid.unworked(x, y, z); }
        @Override public FurnitureSpec furniture(int x, int y, int z) { return ready(x, y, z) ? grid.furniture(x, y, z) : null; }
    }

    private static Survey survey(ServerLevel level, BlockPos root, Direction outward) {
        if (level == null || root == null || outward == null || outward.getAxis().isVertical()
                || !level.getServer().isSameThread()) return null;
        Guard grid = new Guard(level);
        BlockPos outside = root.relative(outward), inside = root.relative(outward.getOpposite());
        if (!grid.ready(root.getX(), root.getY(), root.getZ())
                || !grid.ready(outside.getX(), outside.getY(), outside.getZ())
                || !grid.ready(inside.getX(), inside.getY(), inside.getZ())
                || !level.getBlockState(root).is(Blocks.SEA_LANTERN)
                || !level.getBlockState(outside).isAir()
                || grid.kind(inside.getX(), inside.getY(), inside.getZ()) != BlockGrid.Kind.OPEN) return null;
        RoomScan.Room room = RoomScan.scan(grid, pos(inside), RoomScan.DEFAULT_MAX_VOLUME);
        if (grid.missing || !room.enclosed() || room.interior().isEmpty()) return null;
        Set<Pos> cells = new HashSet<>(room.interior());
        for (Pos p : room.interior()) for (Direction d : Direction.values()) {
            Pos n = p.offset(d.getStepX(), d.getStepY(), d.getStepZ());
            if (!grid.ready(n.x(), n.y(), n.z())) return null;
            cells.add(n);
        }
        int maxDepth = 0;
        for (Pos p : room.interior()) maxDepth = Math.max(maxDepth, depth(p, root, outward));
        Survey survey = new Survey(room);
        for (Pos p : cells) {
            BlockPos at = new BlockPos(p.x(), p.y(), p.z());
            BlockState state = level.getBlockState(at);
            int depth = depth(p, root, outward);
            Direction left = outward.getOpposite().getCounterClockWise();
            int side = (p.x() - root.getX()) * left.getStepX() + (p.z() - root.getZ()) * left.getStepZ();
            int index=(depth*2>maxDepth?2:0)+(side<0?1:0);
            Zone z=survey.zones[index];
            if (state.is(RoomClimates.GROW_LIGHTS) && GrowRooms.lit(state)) { survey.lamps++; z.lamps++; }
            // Irrigate the inside floor only. Never wet soil next to an outside wall.
            if (state.getBlock() instanceof FarmBlock && state.hasProperty(FarmBlock.MOISTURE)
                    && room.interior().contains(p.offset(0,1,0))) {
                z.farmland++;
                int moisture=state.getValue(FarmBlock.MOISTURE);
                if (state.is(Blocks.FARMLAND) && (moisture<survey.moisture[index]
                        || moisture==survey.moisture[index] && survey.driest[index]!=null
                        && at.compareTo(survey.driest[index])<0)) {
                    survey.moisture[index]=moisture;
                    survey.driest[index]=at;
                }
                if (state.getValue(FarmBlock.MOISTURE) == 0) z.dry++;
            }
            if (room.interior().contains(p) && state.getBlock() instanceof CropBlock) {
                z.crops++;
                if (!state.is(GrowRooms.SUNLESS_CROPS) && GrowRoom.skyFails(GrowRooms.place(level, at), GrowRooms.INSTANCE.spec())) z.dark++;
                z.minLight = Math.min(z.minLight, level.getBrightness(LightLayer.BLOCK, at));
            }
            if ((room.doors().contains(p) || room.windowCells().contains(p))
                    && opening(state)) z.openings++;
        }
        return survey;
    }
    private static boolean opening(BlockState state) {
        if (!state.getFluidState().isEmpty()) return false;
        Property<?> latch = state.getBlock().getStateDefinition().getProperty("windowstate");
        if (latch != null) return openLatch(state, latch);
        return state.hasProperty(BlockStateProperties.OPEN) && state.getValue(BlockStateProperties.OPEN);
    }
    private static <T extends Comparable<T>> boolean openLatch(BlockState state, Property<T> latch) {
        String value = latch.getName(state.getValue(latch));
        return value.equals("open") || value.equals("open_left") || value.equals("open_right");
    }
    private static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }
    private static int depth(Pos p, BlockPos root, Direction outward) {
        return (root.getX() - p.x()) * outward.getStepX() + (root.getZ() - p.z()) * outward.getStepZ();
    }
}
