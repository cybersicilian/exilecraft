package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.city.Rect;
import com.cybersicilian.exile_wilderness.city.Side;
import com.cybersicilian.exile_core.world.decor.DecorPalettes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Where a capital is drawn: city coordinates (x east, z south, y up from the levelled ground's first free block, so
 * the ground itself is y = -1) clipped to the chunk being generated. Also reads the style's block specs: "a|b|c"
 * names alternatives, of which {@link #first} takes the first installed (a fallback chain: Create's framed glass,
 * else plain panes) and {@link #vary} picks one per column (cobblestone with gravel among it).
 */
final class CityCanvas {
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Map<String, List<BlockState>> SPECS = new ConcurrentHashMap<>();

    final WorldGenLevel level;
    final BoundingBox box;
    final BlockPos origin;
    final long seed;
    final com.cybersicilian.exile_wilderness.world.wayworks.Section section;

    CityCanvas(WorldGenLevel level, BoundingBox box, BlockPos origin, long seed, com.cybersicilian.exile_wilderness.world.wayworks.Section section) {
        this.level = level;
        this.box = box;
        this.origin = origin;
        this.seed = seed;
        this.section = section;
    }

    /** The same canvas with its ground {@code dy} higher: a terrace's buildings, lamps and features stand on it. */
    CityCanvas lift(int dy) {
        return dy == 0 ? this : new CityCanvas(level, box, origin.above(dy), seed, section);
    }

    BlockPos world(int x, int y, int z) {
        return origin.offset(x, y, z);
    }

    boolean inside(int x, int y, int z) {
        return box.isInside(world(x, y, z));
    }

    /** City columns this chunk holds: {x0, z0, x1, z1}. */
    int[] columns() {
        return new int[] {box.minX() - origin.getX(), box.minZ() - origin.getZ(), box.maxX() - origin.getX(), box.maxZ() - origin.getZ()};
    }

    boolean touches(Rect r) {
        int[] c = columns();
        return r.x1() >= c[0] && r.x0() <= c[2] && r.z1() >= c[1] && r.z0() <= c[3];
    }

    void set(int x, int y, int z, BlockState s) {
        BlockPos p = world(x, y, z);
        if (s != null && box.isInside(p)) {
            level.setBlock(p, s, 2);
            Object b = s.getBlock();
            if (b instanceof CrossCollisionBlock || b instanceof WallBlock || b instanceof StairBlock) {
                level.getChunk(p).markPosForPostprocessing(p); // panes, fences, walls, stairs join up when the chunk is done
            }
        }
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(world(x, y, z));
    }

    /** A random of its own for one spot, so a pick is the same whichever chunk asks. */
    RandomSource rnd(int x, int y, int z) {
        return RandomSource.create(seed ^ ((long) x * 0x9E3779B1L) ^ ((long) z * 0x85EBCA77L) ^ ((long) y << 40));
    }

    /** A decor palette pick for a role, facing a side (null: as the palette has it); null when nothing is installed. */
    BlockState decor(ResourceLocation palette, String role, Side facing, RandomSource rnd) {
        return DecorPalettes.state(palette, role, Map.of(), facing == null ? null : dir(facing), rnd);
    }

    static Direction dir(Side s) {
        return switch (s) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }

    static BlockState with(BlockState s, String property, String value) {
        return DecorPalettes.with(s, property, value);
    }

    static BlockState facing(BlockState s, Side side) {
        return with(s, "facing", dir(side).getSerializedName());
    }

    /**
     * A hipped roof: rings of stairs climbing toward the middle from the base rect at y, one block up per ring, capped
     * with {@code cap} where the rings meet. A roof block without stairs (wool) is laid as it is.
     */
    void pyramid(Rect base, int y, BlockState stair, BlockState cap) {
        Rect ring = base;
        for (int k = 0; ring != null; k++, ring = ring.inset(1)) {
            int cx2 = ring.x0() + ring.x1();
            int cz2 = ring.z0() + ring.z1();
            boolean last = ring.w() <= 2 || ring.d() <= 2;
            for (int x = ring.x0(); x <= ring.x1(); x++) {
                for (int z = ring.z0(); z <= ring.z1(); z++) {
                    if (last) {
                        set(x, y + k, z, cap);
                    } else if (ring.edge(x, z)) {
                        set(x, y + k, z, facing(stair, Side.toward(cx2 - 2 * x, cz2 - 2 * z)));
                    }
                }
            }
            if (last) {
                return;
            }
        }
    }

    // ---- block specs ---------------------------------------------------------------------------------------------

    static List<BlockState> all(String spec) {
        return SPECS.computeIfAbsent(spec == null ? "" : spec, k -> {
            List<BlockState> out = new ArrayList<>();
            for (String id : k.split("\\|")) {
                ResourceLocation rl = ResourceLocation.tryParse(id.trim());
                if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) {
                    out.add(BuiltInRegistries.BLOCK.get(rl).defaultBlockState());
                }
            }
            return List.copyOf(out);
        });
    }

    static BlockState first(String spec, BlockState fallback) {
        List<BlockState> l = all(spec);
        return l.isEmpty() ? fallback : l.get(0);
    }

    static BlockState vary(String spec, int x, int z, BlockState fallback) {
        List<BlockState> l = all(spec);
        return l.isEmpty() ? fallback : l.get(Math.floorMod(hash(x, z), l.size()));
    }

    static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return h ^ (h >>> 15);
    }
}
