package com.cybersicilian.exile_wilderness.world.wonder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * What the wonders' masons share: block specs as the capitals read them ("a|b|c": the first installed, or one picked
 * by position), a block of another mod by id with a fallback (Exile Legends' shackle posts and hearths, which Exile
 * Wilderness does not compile against), a smooth roughness for rock faces, and the clip of a piece to its chunk.
 */
public final class WonderBlocks {
    private static final Map<String, List<BlockState>> SPECS = new ConcurrentHashMap<>();

    private WonderBlocks() {
    }

    static List<BlockState> all(String spec) {
        return SPECS.computeIfAbsent(spec, k -> {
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

    /** The first of the spec's blocks that is installed, else {@code fallback}. */
    public static BlockState first(String spec, BlockState fallback) {
        List<BlockState> l = all(spec);
        return l.isEmpty() ? fallback : l.get(0);
    }

    /** One of the spec's installed blocks, the same at a position whichever chunk asks. */
    public static BlockState vary(String spec, int x, int y, int z) {
        List<BlockState> l = all(spec);
        return l.isEmpty() ? Blocks.STONE.defaultBlockState() : l.get(Math.floorMod(hash(x, y, z), l.size()));
    }

    /** A block state by id and properties ("exile_legends:magma_hearth[lit=false]"), else {@code fallback}. */
    public static BlockState state(String spec, BlockState fallback) {
        BlockState s = RopeLiftBlocks.state(spec);
        return s == null || s.isAir() ? fallback : s;
    }

    public static BlockState of(Block b) {
        return b.defaultBlockState();
    }

    public static int hash(int x, int y, int z) {
        int h = x * 73856093 ^ y * 83492791 ^ z * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return h ^ (h >>> 15);
    }

    /** The part of a piece's box that lies in the chunk being made. */
    public static BoundingBox clip(BoundingBox chunk, BoundingBox piece) {
        return new BoundingBox(Math.max(chunk.minX(), piece.minX()), Math.max(chunk.minY(), piece.minY()),
                Math.max(chunk.minZ(), piece.minZ()), Math.min(chunk.maxX(), piece.maxX()),
                Math.min(chunk.maxY(), piece.maxY()), Math.min(chunk.maxZ(), piece.maxZ()));
    }

    /**
     * Stands one of another mod's people at a block, kept from despawning, as the capitals stand their residents;
     * nothing when the type is not installed (Exile Legends' overseers and bondsmen) or the block is another chunk's.
     */
    public static void station(WorldGenLevel level, BoundingBox box, BlockPos at, String type, float yaw) {
        if (!box.isInside(at)) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(type);
        EntityType<?> kind = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        Entity e = kind == null ? null : kind.create(level.getLevel());
        if (!(e instanceof Mob mob)) {
            return;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
    }

    /** A container holding a find: its loot is rolled when it is first opened (docs/loot-finds.md). */
    public static void loot(WorldGenLevel level, BoundingBox box, BlockPos at, BlockState container, String table, long seed) {
        if (!box.isInside(at)) {
            return;
        }
        level.setBlock(at, LootHolds.forLoot(container), 2);
        RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(seed ^ at.asLong()), at,
                ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table)));
    }

    /**
     * A smooth roughness in [-1, 1] over space, {@code cell} blocks to a swell: value noise on a lattice of position
     * hashes, the same wherever it is asked, so rock faces drawn a chunk at a time meet.
     */
    public static double rough(int x, int y, int z, int cell) {
        double fx = (double) x / cell;
        double fy = (double) y / cell;
        double fz = (double) z / cell;
        int x0 = (int) Math.floor(fx);
        int y0 = (int) Math.floor(fy);
        int z0 = (int) Math.floor(fz);
        double tx = smooth(fx - x0);
        double ty = smooth(fy - y0);
        double tz = smooth(fz - z0);
        double v = 0;
        for (int i = 0; i < 8; i++) {
            int dx = i & 1;
            int dy = (i >> 1) & 1;
            int dz = (i >> 2) & 1;
            double w = (dx == 1 ? tx : 1 - tx) * (dy == 1 ? ty : 1 - ty) * (dz == 1 ? tz : 1 - tz);
            v += w * (Math.floorMod(hash(x0 + dx, y0 + dy, z0 + dz), 2001) / 1000.0 - 1.0);
        }
        return v;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }
}
