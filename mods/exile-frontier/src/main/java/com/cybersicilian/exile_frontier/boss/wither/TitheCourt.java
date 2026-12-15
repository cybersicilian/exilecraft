package com.cybersicilian.exile_frontier.boss.wither;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The Tithe Court ({@code exile_frontier:tithe_court}; docs/bosses/10-wither.md § Summon and arena; #2293): the only
 * place the Wither can be called. A round court 37 blocks across about its dais block: a floor of tithe brick, a
 * 9-block obsidian dais one block high, walls four high with a gate on each side, four Tithe Posts on the diagonals
 * 14 blocks out, each over a 3×3 plate, and four 3-wide soul furrows from the dais to the gates. The whole court is
 * one rule, {@link #at}, about the dais block, so worldgen (a chunk's share at a time), a GameTest and the fight's
 * own reading of where a furrow, a plate or a gate lies all agree. It is laid in code, as the Hall of Standards is;
 * where it stands is data (the structure's {@code biomes} tag and its set's spread). The plan hangs it on a Better
 * Fortresses bridge; that mod's pieces cannot be read on this machine, so the court stands on its own in the Nether
 * (DESIGN-CALLS, "The Wither's layer").
 */
public final class TitheCourt {
    /** The court's floor radius, the walls' outer edge and how far its box reaches. */
    public static final double FLOOR = 18.0, WALL = 19.5;
    public static final int REACH = 20, DOWN = 3, UP = 16, POST = 10, DAIS = 4;
    /** The four posts' offsets from the dais block: north-east, south-east, south-west, north-west. */
    public static final int[][] POSTS = {{POST, -POST}, {POST, POST}, {-POST, POST}, {-POST, -POST}};

    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileFrontier.MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<Court>> STRUCTURE =
            STRUCTURES.register("tithe_court", () -> () -> Court.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("tithe_court", () -> Piece::new);

    private TitheCourt() {
    }

    static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    /** Whether ({@code dx}, {@code dz}) from the dais lies in one of the four soul furrows. */
    public static boolean furrow(int dx, int dz) {
        if (dx * dx + dz * dz > FLOOR * FLOOR) return false;
        return Math.abs(dx) <= 1 && Math.abs(dz) > DAIS || Math.abs(dz) <= 1 && Math.abs(dx) > DAIS;
    }

    /** Which post's plate ({@code dx}, {@code dz}) lies on (an index into {@link #POSTS}), or -1. */
    public static int plate(int dx, int dz) {
        for (int i = 0; i < POSTS.length; i++) {
            if (Math.abs(dx - POSTS[i][0]) <= 1 && Math.abs(dz - POSTS[i][1]) <= 1) return i;
        }
        return -1;
    }

    private static boolean wall(int dx, int dz) {
        double r2 = dx * dx + dz * dz;
        return r2 > FLOOR * FLOOR && r2 <= WALL * WALL;
    }

    /** Whether ({@code dx}, {@code dz}) is a gate's opening in the wall. */
    public static boolean gate(int dx, int dz) {
        return wall(dx, dz) && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
    }

    /** The gates' cells about the dais block: what the fight closes with grates. */
    public static List<BlockPos> gates(BlockPos dais) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                if (!gate(dx, dz)) continue;
                for (int dy = 0; dy <= 2; dy++) out.add(dais.offset(dx, dy, dz));
            }
        }
        return out;
    }

    /** The furrows' cells about the dais block, at the height soul fire stands, each with its distance out. */
    public static List<BlockPos> furrows(BlockPos dais) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                if (furrow(dx, dz)) out.add(dais.offset(dx, 0, dz));
            }
        }
        return out;
    }

    /** What the court puts at an offset from its dais block, or null where it leaves the Nether alone. */
    public static @Nullable BlockState at(int dx, int dy, int dz) {
        double r2 = dx * dx + dz * dz;
        if (r2 > WALL * WALL || dy < -DOWN || dy > UP) return null;
        boolean inside = r2 <= FLOOR * FLOOR;
        if (dy < -1) return Blocks.NETHER_BRICKS.defaultBlockState();
        if (dy == -1) {
            if (inside && (furrow(dx, dz) || plate(dx, dz) >= 0)) return WitherRegistry.TITHE_SOIL.get().defaultBlockState();
            return WitherRegistry.TITHE_BRICK.get().defaultBlockState();
        }
        if (!inside) { // the wall ring
            if (gate(dx, dz)) return dy <= 2 ? Blocks.AIR.defaultBlockState()
                    : dy == 3 ? WitherRegistry.TITHE_BRICK.get().defaultBlockState() : dy == 4 ? Blocks.AIR.defaultBlockState() : null;
            if (dy <= 3) return WitherRegistry.TITHE_BRICK.get().defaultBlockState();
            return dy == 4 ? Blocks.NETHER_BRICK_FENCE.defaultBlockState() : null;
        }
        if (dy == 0) {
            if (dx == 0 && dz == 0) return WitherRegistry.TITHE_DAIS.get().defaultBlockState();
            if (dx * dx + dz * dz <= (DAIS + 0.5) * (DAIS + 0.5)) return Blocks.OBSIDIAN.defaultBlockState();
        }
        for (int[] post : POSTS) {
            if (dx == post[0] && dz == post[1]) {
                if (dy == 0) return Blocks.OBSIDIAN.defaultBlockState();
                if (dy == 1) return WitherRegistry.TITHE_POST.get().defaultBlockState();
            }
        }
        return Blocks.AIR.defaultBlockState();
    }

    public static BoundingBox box(BlockPos dais) {
        return new BoundingBox(dais.getX() - REACH, dais.getY() - DOWN, dais.getZ() - REACH,
                dais.getX() + REACH, dais.getY() + UP, dais.getZ() + REACH);
    }

    /** Lays the court about {@code dais}, whole or, with {@code clip}, only the part inside that box. */
    public static void build(LevelAccessor level, BlockPos dais, @Nullable BoundingBox clip) {
        BoundingBox box = box(dais);
        int x0 = box.minX(), x1 = box.maxX(), y0 = box.minY(), y1 = box.maxY(), z0 = box.minZ(), z1 = box.maxZ();
        if (clip != null) {
            x0 = Math.max(x0, clip.minX());
            x1 = Math.min(x1, clip.maxX());
            y0 = Math.max(y0, clip.minY());
            y1 = Math.min(y1, clip.maxY());
            z0 = Math.max(z0, clip.minZ());
            z1 = Math.min(z1, clip.maxZ());
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockState state = at(x - dais.getX(), y - dais.getY(), z - dais.getZ());
                    if (state != null) level.setBlock(at.set(x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The structure: one court, its dais block at a fixed height over the Nether's lava sea. */
    public static final class Court extends Structure {
        public static final MapCodec<Court> CODEC = simpleCodec(Court::new);
        /** The dais block's height: the floor stands a dozen blocks over the lava sea (y 31). */
        static final int HEIGHT = 45;

        public Court(StructureSettings settings) {
            super(settings);
        }

        @Override
        public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
            ChunkPos chunk = ctx.chunkPos();
            BlockPos dais = new BlockPos(chunk.getMiddleBlockX(), HEIGHT, chunk.getMiddleBlockZ());
            return Optional.of(new GenerationStub(dais, b -> b.addPiece(new Piece(dais))));
        }

        @Override
        public StructureType<?> type() {
            return STRUCTURE.get();
        }
    }

    /** The court's one piece: it keeps the dais and lays each chunk's share. */
    public static final class Piece extends StructurePiece {
        private final BlockPos dais;

        Piece(BlockPos dais) {
            super(PIECE.get(), 0, box(dais));
            this.dais = dais;
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(PIECE.get(), tag);
            this.dais = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putInt("x", dais.getX());
            tag.putInt("y", dais.getY());
            tag.putInt("z", dais.getZ());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            build(level, dais, chunkBox);
        }
    }
}
