package com.cybersicilian.exile_wilderness.world.keep;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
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
 * Kaplan's Keep, the Core's fortress over its lava sea at the centre of the world (docs/bosses/23-kaplan.md). One copy,
 * at the Core's centre (structure set {@code kaplans_keep}: a landmark placement of radius 0), on the plinth the
 * Core's terrain raises for it. The keep is cut into one piece per chunk column ({@link Piece}); each draws its own
 * share from {@link KeepPlan}, which is fixed, so the pieces need no plan of their own saved.
 */
public final class KaplansKeep extends Structure {
    public static final MapCodec<KaplansKeep> CODEC = simpleCodec(KaplansKeep::new);

    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<KaplansKeep>> TYPE =
            STRUCTURES.register("kaplans_keep", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("kaplans_keep", () -> Piece::new);

    public KaplansKeep(StructureSettings settings) {
        super(settings);
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        if (chunk.x != 0 || chunk.z != 0) {
            return Optional.empty(); // the terrain's plinth stands at the centre, so the keep does too
        }
        BlockPos origin = BlockPos.ZERO;
        return Optional.of(new GenerationStub(origin, builder -> {
            Rect e = KeepPlan.EXTENT;
            for (int cx = e.minX() >> 4; cx <= e.maxX() >> 4; cx++) {
                for (int cz = e.minZ() >> 4; cz <= e.maxZ() >> 4; cz++) {
                    builder.addPiece(new Piece(origin, new BoundingBox(cx << 4, KeepPlan.BOTTOM, cz << 4,
                            (cx << 4) + 15, KeepPlan.TOP, (cz << 4) + 15)));
                }
            }
        }));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    /** One chunk column's share of the keep. */
    public static final class Piece extends StructurePiece {
        private final BlockPos origin;

        Piece(BlockPos origin, BoundingBox tile) {
            super(PIECE.get(), 0, tile);
            this.origin = origin;
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(PIECE.get(), tag);
            this.origin = BlockPos.of(tag.getLong("origin"));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putLong("origin", origin.asLong());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            KeepCanvas canvas = new KeepCanvas(level, chunkBox, origin);
            KeepWards.build(canvas);
            KeepHall.build(canvas);
        }
    }
}
