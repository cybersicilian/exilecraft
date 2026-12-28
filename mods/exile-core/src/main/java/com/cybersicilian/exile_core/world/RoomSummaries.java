package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.IndoorClimate;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_core.food.campfire.SaltPanBlock;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTraits;
import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.function.BiConsumer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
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
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;

/** Builds the one {@link RoomSummary} from a scanned room in a real level. Every mod reads rooms through this. */
public final class RoomSummaries {
    /** Work blocks without a block entity (smithing table, anvil, loom...); anything with a block entity counts too. */
    public static final TagKey<Block> WORK_BLOCKS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_core", "work_blocks"));

    /** Hives and apiaries, the room's {@link RoomTraits#HIVE} trait. */
    public static final TagKey<Block> HIVES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_core", "room/hive"));

    /**
     * A system that judges rooms names what it found in one ({@link RoomTraits}), from the summary so far and the
     * level; it reads, never scans. Registered during setup ({@code world/CoreRoomTraits}).
     */
    @FunctionalInterface
    public interface TraitSource {
        void add(Level level, RoomScan.Room room, RoomSummary summary, Map<String, Integer> out);
    }

    private static final List<TraitSource> TRAITS = new CopyOnWriteArrayList<>();

    /** Call during setup. */
    public static void trait(TraitSource source) { TRAITS.add(source); }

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

    /** Climate-only walks skip animal queries, room grading and every mod's workshop traits. */
    public static RoomClimate.Effects climate(Level level, RoomScan.Room room, Set<BlockPos> shell) {
        return climate(level, room, shell, null);
    }

    /** Visit each non-air cell and exposed surface once. The position is borrowed, copy it to retain it. */
    public static RoomClimate.Effects climate(Level level, RoomScan.Room room, Set<BlockPos> shell,
            BiConsumer<BlockPos, BlockState> visitor) {
        return RoomAirflow.connect(level, room, walk(level, room, shell, null, visitor), null);
    }

    static RoomClimate.Effects localClimate(Level level, RoomScan.Room room) {
        return walk(level, room, new HashSet<>(), null, null);
    }

    private static final class Details {
        final Map<String, Integer> materials = new HashMap<>();
        final Map<String, Integer> traits;
        final Set<String> work = new HashSet<>();
        long lightSum;

        Details(RoomScan.Room room) { traits = new HashMap<>(RoomTraits.shape(room)); }

        // A covered pan and its heat source can both be in the shell. Count each pan once.
        void pan(Level level, BlockPos at, BlockState s) {
            if (!(s.getBlock() instanceof SaltPanBlock)) return;
            BlockState below = level.getBlockState(at.below());
            if (!below.is(RoomClimates.HEAT)) return;
            traits.merge(IndoorClimate.STOVE, 1, Integer::sum);
            if (!RoomClimates.Tally.heats(below)) return;
            traits.merge(IndoorClimate.HEATED, 1, Integer::sum);
            if (s.getValue(SaltPanBlock.WATER) > 0) traits.merge(IndoorClimate.STEAM, 1, Integer::sum);
        }

        void interior(Level level, BlockPos at, BlockState s) {
            pan(level, at, s);
            lightSum += level.getBrightness(LightLayer.BLOCK, at);
            if ((s.hasBlockEntity() && !s.is(BlockTags.BEDS)) || s.is(WORK_BLOCKS)) work.add(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
            blockTraits(s, traits);
        }

        void shell(Level level, BlockPos at, BlockState w) {
            pan(level, at, w);
            if (!w.isAir()) materials.merge(BuiltInRegistries.BLOCK.getKey(w.getBlock()).getPath(), 1, Integer::sum);
            blockTraits(w, traits);
        }
    }

    public static RoomSummary of(Level level, RoomScan.Room room) {
        return of(level, room, null);
    }

    /** Keep the air network in the cache footprint, never in this room's furniture, occupancy or ownership. */
    public static RoomSummary of(Level level, RoomScan.Room room, Set<Pos> footprint) {
        Map<String, Integer> furniture = new HashMap<>();
        Map<String, Integer> hints = new HashMap<>();
        for (RoomScan.Placed p : room.furniture()) {
            furniture.merge(p.spec().category(), 1, Integer::sum);
            hints.merge(p.spec().roomHint(), 1, Integer::sum);
        }
        Details details = new Details(room);
        RoomClimate.Effects effects = RoomAirflow.connect(level, room,
                walk(level, room, new HashSet<>(), details, null), footprint);
        int light = room.interior().isEmpty() ? 0 : (int) (details.lightSum / room.interior().size());
        int animals = animals(level, room);
        if (animals > 0) details.traits.put(RoomTraits.ANIMAL, animals);
        RoomSummary summary = new RoomSummary(room.volume(), furniture, hints, details.materials, details.work, light, room.windows(),
                room.doorCount(), effects.crops(), effects, details.traits);
        Map<String, Integer> found = new HashMap<>();
        for (TraitSource t : TRAITS) {
            try {
                t.add(level, room, summary, found);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Room trait source failed; skipping it", ex);
            }
        }
        return summary.withTraits(found);
    }

    /** One definition of exposure for both the room panel and weathering. */
    private static RoomClimate.Effects walk(Level level, RoomScan.Room room, Set<BlockPos> shell, Details details,
            BiConsumer<BlockPos, BlockState> visitor) {
        shell.clear();
        int crops = 0;
        RoomClimates.Tally climate = new RoomClimates.Tally(level);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Pos p : room.interior()) {
            at.set(p.x(), p.y(), p.z());
            BlockState s = level.getBlockState(at);
            climate.interior(at, s);
            if (visitor != null && !s.isAir()) visitor.accept(at, s);
            if (s.getBlock() instanceof CropBlock || s.is(Blocks.FARMLAND)) crops++;
            if (details != null) details.interior(level, at, s);
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (!room.interior().contains(new Pos(n.getX(), n.getY(), n.getZ())) && shell.add(n)) {
                    BlockState w = level.getBlockState(n);
                    climate.shell(n, w);
                    if (visitor != null && !w.isAir()) visitor.accept(n, w);
                    if (w.is(Blocks.FARMLAND)) crops++;
                    if (details != null) details.shell(level, n, w);
                }
            }
        }
        return climate.effects(room, crops);
    }

    /** A block's traits: the workroom families its tags put it in, and whether it is a hive. */
    private static void blockTraits(BlockState s, Map<String, Integer> traits) {
        if (s.isAir()) return;
        if (s.is(HIVES)) traits.merge(RoomTraits.HIVE, 1, Integer::sum);
        s.getTags().forEach(t -> {
            if (t.location().getNamespace().equals(ExileCore.MODID) && t.location().getPath().startsWith(RoomTraits.WORKROOM)) {
                traits.merge(t.location().getPath(), 1, Integer::sum);
            }
        });
    }

    /** Farm animals standing in the room's cells. Only loaded entities; one box query over the room's bounds. */
    private static int animals(Level level, RoomScan.Room room) {
        if (room.interior().isEmpty() || !room.enclosed()) return 0;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Pos p : room.interior()) {
            b[0] = Math.min(b[0], p.x()); b[1] = Math.min(b[1], p.y()); b[2] = Math.min(b[2], p.z());
            b[3] = Math.max(b[3], p.x()); b[4] = Math.max(b[4], p.y()); b[5] = Math.max(b[5], p.z());
        }
        AABB box = new AABB(b[0], b[1], b[2], b[3] + 1, b[4] + 1, b[5] + 1);
        return level.getEntitiesOfClass(Animal.class, box,
                a -> room.interior().contains(new Pos(a.getBlockX(), a.getBlockY(), a.getBlockZ()))).size();
    }
}
