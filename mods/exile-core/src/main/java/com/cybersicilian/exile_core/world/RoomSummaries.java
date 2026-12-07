package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Builds the one {@link RoomSummary} from a scanned room in a real level. Every mod reads rooms through this. */
public final class RoomSummaries {
    /** Work blocks without a block entity (smithing table, anvil, loom...); anything with a block entity counts too. */
    public static final TagKey<Block> WORK_BLOCKS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_core", "work_blocks"));

    private RoomSummaries() {}

    /**
     * The room around {@code pos} (a machine's or a block's place): scanned from the cell itself if open, else from the
     * first open cell beside it, above first. Null when no cell beside it is open.
     */
    public static RoomSummary around(Level level, BlockPos pos) {
        RoomScan.Room room = roomAround(level, pos, RoomScan.DEFAULT_MAX_VOLUME);
        return room == null ? null : of(level, room);
    }

    /** The scanned room around {@code pos}, found as {@link #around} finds it, up to {@code maxVolume}; null when none is open. */
    public static RoomScan.Room roomAround(Level level, BlockPos pos, int maxVolume) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        BlockPos start = openCellAt(grid, pos);
        if (start == null) return null;
        return RoomScan.scan(grid, new Pos(start.getX(), start.getY(), start.getZ()), maxVolume);
    }

    private static BlockPos openCellAt(LevelBlockGrid grid, BlockPos pos) {
        if (grid.kind(pos.getX(), pos.getY(), pos.getZ()) == BlockGrid.Kind.OPEN) return pos;
        Direction[] order = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};
        for (Direction d : order) {
            BlockPos n = pos.relative(d);
            if (grid.kind(n.getX(), n.getY(), n.getZ()) == BlockGrid.Kind.OPEN) return n;
        }
        return null;
    }

    public static RoomSummary of(Level level, RoomScan.Room room) {
        Map<String, Integer> furniture = new HashMap<>();
        Map<String, Integer> hints = new HashMap<>();
        for (RoomScan.Placed p : room.furniture()) {
            furniture.merge(p.spec().category(), 1, Integer::sum);
            hints.merge(p.spec().roomHint(), 1, Integer::sum);
        }
        Map<String, Integer> materials = new HashMap<>();
        Set<String> work = new HashSet<>();
        Set<BlockPos> shell = new HashSet<>();
        long lightSum = 0;
        int crops = 0;
        RoomClimates.Tally climate = new RoomClimates.Tally(level);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Pos p : room.interior()) {
            at.set(p.x(), p.y(), p.z());
            BlockState s = level.getBlockState(at);
            climate.interior(at, s);
            lightSum += level.getBrightness(LightLayer.BLOCK, at);
            if (s.getBlock() instanceof CropBlock || s.is(Blocks.FARMLAND)) crops++;
            if ((s.hasBlockEntity() && !s.is(BlockTags.BEDS)) || s.is(WORK_BLOCKS)) work.add(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (!room.interior().contains(new Pos(n.getX(), n.getY(), n.getZ())) && shell.add(n)) {
                    BlockState w = level.getBlockState(n);
                    climate.shell(n, w);
                    if (!w.isAir()) materials.merge(BuiltInRegistries.BLOCK.getKey(w.getBlock()).getPath(), 1, Integer::sum);
                    if (w.is(Blocks.FARMLAND)) crops++;
                }
            }
        }
        int light = room.interior().isEmpty() ? 0 : (int) (lightSum / room.interior().size());
        return new RoomSummary(room.volume(), furniture, hints, materials, work, light, room.windows(),
                room.doors().size(), crops, climate.effects(room, crops));
    }
}
