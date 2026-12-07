package com.cybersicilian.exile_wilderness.world.cannon;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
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
 * The Stellar Cannon's overworld section and the Vigil round it (docs/stellar-cannon.md). One copy, due south of the
 * Foundry in the Boundary Seas near the south pole (structure set {@code stellar_cannon}: a landmark on bearing 180),
 * only on a world that has the Boundary Seas. Cut into one piece per chunk column ({@link Piece}); each draws its own
 * share from {@link CannonPlan}, which is fixed, so the pieces save nothing but where they are.
 */
public final class StellarCannon extends Structure {
    public static final MapCodec<StellarCannon> CODEC = simpleCodec(StellarCannon::new);

    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<StellarCannon>> TYPE =
            STRUCTURES.register("stellar_cannon", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("stellar_cannon", () -> Piece::new);

    /** The lowest and highest blocks drawn: the barrel's base and the chargers' cradles with room over them. */
    static final int BOTTOM = CannonPlan.BASE;
    static final int TOP = CannonPlan.CROWN + 10;

    public StellarCannon(StructureSettings settings) {
        super(settings);
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        if (chunk.x != CannonPlan.CENTRE_X >> 4 || chunk.z != CannonPlan.CENTRE_Z >> 4 || !RingInstaller.sea().on()) {
            return Optional.empty(); // the plan is fixed at the pole, which only a world with the Boundary Seas has
        }
        BlockPos axis = new BlockPos(CannonPlan.CENTRE_X, CannonPlan.WATER + 1, CannonPlan.CENTRE_Z);
        return Optional.of(new GenerationStub(axis, builder -> {
            int edge = (int) Math.ceil(CannonPlan.EDGE);
            for (int cx = (CannonPlan.CENTRE_X - edge) >> 4; cx <= (CannonPlan.CENTRE_X + edge) >> 4; cx++) {
                for (int cz = (CannonPlan.CENTRE_Z - edge) >> 4; cz <= (CannonPlan.CENTRE_Z + edge) >> 4; cz++) {
                    if (nearest(cx, cz) <= CannonPlan.EDGE) {
                        builder.addPiece(new Piece(new BoundingBox(cx << 4, BOTTOM, cz << 4, (cx << 4) + 15, TOP, (cz << 4) + 15)));
                    }
                }
            }
        }));
    }

    /** How near a chunk's nearest column centre comes to the bore's axis. */
    private static double nearest(int cx, int cz) {
        double x = Math.clamp(CannonPlan.CENTRE_X, (cx << 4) + 0.5, (cx << 4) + 15.5) - CannonPlan.CENTRE_X;
        double z = Math.clamp(CannonPlan.CENTRE_Z, (cz << 4) + 0.5, (cz << 4) + 15.5) - CannonPlan.CENTRE_Z;
        return CannonPlan.radius(x, z);
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    /** One chunk column's share of the Cannon and the Vigil. */
    public static final class Piece extends StructurePiece {
        Piece(BoundingBox tile) {
            super(PIECE.get(), 0, tile);
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(PIECE.get(), tag);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            BlockPos origin = new BlockPos(CannonPlan.CENTRE_X, 0, CannonPlan.CENTRE_Z);
            KeepCanvas canvas = new KeepCanvas(level, chunkBox, origin);
            int x0 = chunkBox.minX() - origin.getX();
            int z0 = chunkBox.minZ() - origin.getZ();
            for (int x = x0; x <= x0 + 15; x++) {
                for (int z = z0; z <= z0 + 15; z++) {
                    double r = CannonPlan.radius(x, z);
                    if (r < CannonPlan.MOAT) {
                        CannonBarrel.column(canvas, x, z);
                    } else if (r < CannonPlan.EDGE) {
                        Vigil.column(canvas, x, z);
                    }
                }
            }
            CannonBarrel.chargers(canvas);
            Vigil.features(canvas);
        }
    }
}
