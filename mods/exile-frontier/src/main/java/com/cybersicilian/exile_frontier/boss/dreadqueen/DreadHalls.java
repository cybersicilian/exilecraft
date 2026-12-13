package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Hall of Standards in the world ({@code exile_frontier:hall_of_standards}; docs/bosses/29-dread-queen.md § Summon
 * and arena; #3113): the structure type and its one piece. The hall stands on dry ground in the middle of its chunk,
 * its floor at the ground's height; every chunk it touches lays its own share of {@link HallOfStandards#at}. Where it
 * stands is data: the structure's {@code biomes} tag ({@code #exile_frontier:has_hall_of_standards}) and its
 * structure set's spread.
 */
public final class DreadHalls {
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileFrontier.MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<Hall>> STRUCTURE =
            STRUCTURES.register("hall_of_standards", () -> () -> Hall.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("hall_of_standards", () -> Piece::new);

    private DreadHalls() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    /** The structure: one hall, its seat on the ground at the chunk's middle. */
    public static final class Hall extends Structure {
        public static final MapCodec<Hall> CODEC = simpleCodec(Hall::new);

        public Hall(StructureSettings settings) {
            super(settings);
        }

        @Override
        public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
            ChunkPos chunk = ctx.chunkPos();
            int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
            int ground = ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
            int water = ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
            if (water > ground) return Optional.empty(); // never in a lake or the sea
            BlockPos seat = new BlockPos(x, ground, z);
            return Optional.of(new GenerationStub(seat, b -> b.addPiece(new Piece(seat))));
        }

        @Override
        public StructureType<?> type() {
            return STRUCTURE.get();
        }
    }

    /** The hall's one piece: it keeps the seat and lays each chunk's share. */
    public static final class Piece extends StructurePiece {
        private final BlockPos seat;

        Piece(BlockPos seat) {
            super(PIECE.get(), 0, HallOfStandards.box(seat));
            this.seat = seat;
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(PIECE.get(), tag);
            this.seat = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putInt("x", seat.getX());
            tag.putInt("y", seat.getY());
            tag.putInt("z", seat.getZ());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            HallOfStandards.build(level, seat, chunkBox, random);
        }
    }
}
