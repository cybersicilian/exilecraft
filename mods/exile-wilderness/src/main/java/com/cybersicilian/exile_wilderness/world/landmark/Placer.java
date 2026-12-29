package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.GeneratedSign;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import com.cybersicilian.exile_core.world.decor.DecorPalettes;
import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import java.util.HashMap;
import java.util.Map;

/**
 * Writes a landmark's blocks in local coordinates (x right, z forward, y up from the origin), rotated to the piece's
 * facing and clipped to the chunk being generated, so every chunk lays only its own share.
 */
public final class Placer {
    final WorldGenLevel level;
    final ChunkGenerator generator;
    final Ground ground;
    final BoundingBox chunkBox;
    final BlockPos origin;
    final Direction facing;

    public Placer(WorldGenLevel level, ChunkGenerator generator, BoundingBox chunkBox, BlockPos origin, Direction facing) {
        this(level, generator, Ground.generated(level, generator), chunkBox, origin, facing);
    }

    Placer(WorldGenLevel level, ChunkGenerator generator, Ground ground, BoundingBox chunkBox, BlockPos origin, Direction facing) {
        this.level = level;
        this.generator = generator;
        this.ground = ground;
        this.chunkBox = chunkBox;
        this.origin = origin;
        this.facing = facing;
    }

    public BlockPos world(int x, int y, int z) {
        return switch (facing) {
            case NORTH -> origin.offset(-x, y, -z);
            case EAST -> origin.offset(z, y, -x);
            case WEST -> origin.offset(-z, y, x);
            default -> origin.offset(x, y, z);
        };
    }

    /**
     * Where the ground is under world columns. While generating it's the generator's noise, so every chunk of a
     * spread-out landmark (a pylon line) agrees on it whichever chunk is being built, and it ignores what earlier
     * features put there. The build command uses the live world instead (what is really there now).
     */
    interface Ground {
        /** The first free block above the ground (under any water). */
        int y(int wx, int wz);

        /** How deep water stands over the ground (0 on dry land). */
        int water(int wx, int wz);

        /**
         * Each read is a noise-column scan, so a column's ground is kept for the rest of this chunk's build (one Placer
         * per chunk, on one thread): a builder asking groundY and waterOver of one column pays two scans, not three.
         */
        static Ground generated(WorldGenLevel level, ChunkGenerator generator) {
            RandomState rs = level.getLevel().getChunkSource().randomState();
            Map<Long, Integer> floors = new HashMap<>();
            return new Ground() {
                public int y(int wx, int wz) {
                    return floors.computeIfAbsent(ChunkPos.asLong(wx, wz),
                            k -> generator.getBaseHeight(wx, wz, Heightmap.Types.OCEAN_FLOOR_WG, level, rs));
                }

                public int water(int wx, int wz) {
                    return generator.getBaseHeight(wx, wz, Heightmap.Types.WORLD_SURFACE_WG, level, rs) - y(wx, wz);
                }
            };
        }

        static Ground live(WorldGenLevel level) {
            return new Ground() {
                public int y(int wx, int wz) {
                    return level.getHeight(Heightmap.Types.OCEAN_FLOOR, wx, wz);
                }

                public int water(int wx, int wz) {
                    return level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - y(wx, wz);
                }
            };
        }
    }

    /** The ground height (first free block) under a local column; see {@link Ground}. */
    public int groundY(int x, int z) {
        BlockPos p = world(x, 0, z);
        return ground.y(p.getX(), p.getZ());
    }

    /** How deep water stands over the ground under a local column (0 on dry land). */
    public int waterOver(int x, int z) {
        BlockPos p = world(x, 0, z);
        return ground.water(p.getX(), p.getZ());
    }

    /** A world-space horizontal vector (dx, dz) turned into this landmark's local frame. */
    public double[] local(double dx, double dz) {
        return switch (facing) {
            case NORTH -> new double[] {-dx, -dz};
            case EAST -> new double[] {-dz, dx};
            case WEST -> new double[] {dz, -dx};
            default -> new double[] {dx, dz};
        };
    }

    /** Spawns a creature standing at a local block (the flock in a fold), kept from despawning, if it's in this chunk. */
    public <T extends Mob> T spawn(EntityType<T> type, int x, int y, int z, RandomSource rnd) {
        BlockPos p = world(x, y, z);
        if (!chunkBox.isInside(p)) {
            return null;
        }
        T mob = type.create(level.getLevel());
        return mob == null ? null : settle(mob, p, rnd);
    }

    /** Spawns a mod's creature by its id (a pegasus, an eagle), as {@link #spawn}; nothing when the mod is absent. */
    public Mob spawn(ResourceLocation id, int x, int y, int z, RandomSource rnd) {
        BlockPos p = world(x, y, z);
        if (!chunkBox.isInside(p)) {
            return null;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        return type != null && type.create(level.getLevel()) instanceof Mob mob ? settle(mob, p, rnd) : null;
    }

    private <T extends Mob> T settle(T mob, BlockPos p, RandomSource rnd) {
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
        return mob;
    }

    /** A local direction (as if the landmark faced south) turned to the world. */
    public Direction turn(Direction local) {
        if (local.getAxis() == Direction.Axis.Y) {
            return local;
        }
        int steps = switch (facing) {
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
            default -> 0;
        };
        Direction d = local;
        for (int i = 0; i < steps; i++) {
            d = d.getClockWise();
        }
        return d;
    }

    public boolean inside(BlockPos p) {
        return chunkBox.isInside(p);
    }

    /**
     * Whether any column of the local rectangle (x0..x1, z0..z1) falls in this chunk's box: a part wholly outside it
     * writes nothing here, so a builder may skip it (and its ground reads) once its own random draws are made.
     */
    public boolean touches(int x0, int z0, int x1, int z1) {
        BlockPos a = world(x0, 0, z0);
        BlockPos b = world(x1, 0, z1);
        return Math.max(a.getX(), b.getX()) >= chunkBox.minX() && Math.min(a.getX(), b.getX()) <= chunkBox.maxX()
                && Math.max(a.getZ(), b.getZ()) >= chunkBox.minZ() && Math.min(a.getZ(), b.getZ()) <= chunkBox.maxZ();
    }

    /** What each block becomes where the landmark stands (material locality, #3630); the identity unless set. */
    private java.util.function.UnaryOperator<BlockState> local = java.util.function.UnaryOperator.identity();

    /**
     * Builds in the materials of the place (docs/material-locality.md): blocks out of place there become the local
     * ones, and the decor's {@code {wood}} is the local wood, when {@code key} ({@code exile_wilderness:landmark/<kind>})
     * has a rule in the material locality tables. Nothing changes for a landmark without one.
     */
    public Placer localise(String key) {
        net.minecraft.server.level.ServerLevel server = level.getLevel();
        this.local = com.cybersicilian.exile_core.world.locality.Locality.swapper(server, key, origin.getX(), origin.getY(), origin.getZ());
        String wood = com.cybersicilian.exile_core.world.locality.Locality.wood(server, key, origin.getX(), origin.getY(), origin.getZ());
        if (wood != null && !decorVars.containsKey("wood")) {
            java.util.Map<String, String> vars = new java.util.HashMap<>(decorVars);
            vars.put("wood", wood);
            decorVars = Map.copyOf(vars);
        }
        return this;
    }

    public void set(int x, int y, int z, BlockState s) {
        BlockPos p = world(x, y, z);
        if (chunkBox.isInside(p)) {
            LootHolds.place(level, p, com.cybersicilian.exile_core.world.rewrite.StructureRewrites.rewriteOne(local.apply(s)), 2);   // a vanilla work block becomes the pack's station (#2417); storage, a find or a fixture (docs/loot-finds.md)
        }
    }

    public BlockState get(int x, int y, int z) {
        return level.getBlockState(world(x, y, z));
    }

    /** Fills from just under y down to the ground (or depth blocks), so a ruin on a slope stands on its own footing. */
    public void footing(int x, int y, int z, BlockState s, int depth) {
        for (int i = 1; i <= depth; i++) {
            BlockPos p = world(x, y - i, z);
            if (!chunkBox.isInside(p)) {
                continue;
            }
            BlockState here = level.getBlockState(p);
            if (!here.isAir() && !here.canBeReplaced() && here.getFluidState().isEmpty()) {
                return;
            }
            level.setBlock(p, s, 2);
        }
    }

    /**
     * Fills every gap from just under y down {@code depth} blocks, through whatever ground is already there: a keel
     * for a place that is cut into the rock under it, where the rock may stop short or be hollow.
     */
    public void underpin(int x, int y, int z, BlockState s, int depth) {
        if (!chunkBox.isInside(world(x, chunkBox.minY(), z))) {
            return;
        }
        for (int i = 1; i <= depth; i++) {
            BlockPos p = world(x, y - i, z);
            BlockState here = level.getBlockState(p);
            if (here.isAir() || here.canBeReplaced() || !here.getFluidState().isEmpty()) {
                level.setBlock(p, s, 2);
            }
        }
    }

    public void loot(int x, int y, int z, BlockState container, ResourceKey<LootTable> table, RandomSource rnd) {
        BlockPos p = world(x, y, z);
        if (chunkBox.isInside(p)) {
            level.setBlock(p, LootHolds.forLoot(container), 2); // loot only in a find (docs/loot-finds.md)
            RandomizableContainer.setBlockEntityLootTable(level, rnd, p, table);
        }
    }

    /**
     * Loot laid out in the open (docs/loot-finds.md, phase 2; #3324): a spread find at a local block, on top of the
     * table, bench or floor under it. With nothing to lie on (the block under it weathered away, say) the loot goes
     * in a crate there instead, so the place never loses it.
     */
    public void spread(int x, int y, int z, ResourceKey<LootTable> table, RandomSource rnd) {
        BlockPos p = world(x, y, z);
        if (!chunkBox.isInside(p)) return;
        BlockState under = level.getBlockState(p.below());
        boolean rests = !under.isAir() && !under.canBeReplaced() && under.getFluidState().isEmpty();
        level.setBlock(p, rests ? com.cybersicilian.exile_core.loot.find.Finds.block(
                com.cybersicilian.exile_core.loot.find.FindBlock.Look.SPREAD).defaultBlockState()
                : LootHolds.forLoot(Blocks.BARREL.defaultBlockState()), 2);
        RandomizableContainer.setBlockEntityLootTable(level, rnd, p, table);
    }

    /**
     * Loads saved data into the block entity at a local block, as a structure's block NBT would: how a piece places
     * another mod's block by id and sets it up by that mod's data contract (a boss omen's boss, say).
     */
    public void data(int x, int y, int z, CompoundTag tag) {
        BlockPos p = world(x, y, z);
        if (chunkBox.isInside(p) && level.getBlockEntity(p) instanceof BlockEntity be) {
            be.loadCustomOnly(tag, level.registryAccess());
            be.setChanged();
        }
    }

    /**
     * A sign at a local block with up to four lines on its face (a summit's name and height), waxed: the world wrote
     * it, nobody edits it.
     */
    public void sign(int x, int y, int z, BlockState sign, String... lines) {
        BlockPos p = world(x, y, z);
        if (!chunkBox.isInside(p)) {
            return;
        }
        level.setBlock(p, sign, 2);
        if (level.getBlockEntity(p) instanceof SignBlockEntity be) {
            SignText text = be.getFrontText();
            for (int i = 0; i < Math.min(4, lines.length); i++) {
                text = text.setMessage(i, Component.literal(lines[i]));
            }
            GeneratedSign.write(be, text, level.registryAccess());
        }
    }

    /** Template vars for this landmark's decor picks ({@code wood}, {@code stone}), over the palette's own. */
    Map<String, String> decorVars = Map.of();

    public Placer vars(Map<String, String> vars) {
        this.decorVars = Map.copyOf(vars);
        return this;
    }

    /**
     * A decor block for a style's role ({@link DecorPalettes}, #602), facing a local direction (null: as the palette
     * has it), or {@code fallback} when the palette has nothing installed for the role.
     */
    public BlockState decor(ResourceLocation style, String role, Direction localFacing, RandomSource rnd, BlockState fallback) {
        BlockState s = DecorPalettes.state(style, role, decorVars, localFacing == null ? null : turn(localFacing), rnd);
        return s == null ? fallback : s;
    }

    /** Places a decor block for a style's role at a local position; see {@link #decor(ResourceLocation, String, Direction, RandomSource, BlockState)}. */
    public void decor(ResourceLocation style, String role, int x, int y, int z, Direction localFacing, RandomSource rnd, BlockState fallback) {
        BlockPos p = world(x, y, z);
        if (chunkBox.isInside(p)) {
            LootHolds.place(level, p, com.cybersicilian.exile_core.world.rewrite.StructureRewrites.rewriteOne(decor(style, role, localFacing, rnd, fallback)), 2);
        }
    }

    /**
     * Adds a decor piece into empty space only: nothing happens where a block already stands, or when the palette
     * has nothing installed for the role. For furnishing a finished room without overwriting its fittings.
     */
    public void furnish(ResourceLocation style, String role, int x, int y, int z, Direction localFacing, RandomSource rnd) {
        BlockPos p = world(x, y, z);
        if (chunkBox.isInside(p) && level.getBlockState(p).isAir()) {
            BlockState s = decor(style, role, localFacing, rnd, air());
            if (!s.isAir()) {
                LootHolds.place(level, p, s, 2);
            }
        }
    }

    /** A block from another mod when it's installed, else the fallback (Create's brass, say). */
    public static BlockState modBlock(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(fallback).defaultBlockState();
    }

    public static BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }
}
