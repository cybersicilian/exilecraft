package com.cybersicilian.exile_wilderness.world.olsyippius;

import static com.cybersicilian.exile_wilderness.world.olsyippius.OlsyippiusPlan.*;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.capital.Capitals;
import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.wonder.RopeLift;
import com.cybersicilian.exile_wilderness.world.wonder.RopeLiftBlocks;
import com.cybersicilian.exile_wilderness.world.wonder.SiteSearch.Site;
import com.cybersicilian.exile_wilderness.world.wonder.WonderBlocks;
import com.cybersicilian.exile_wilderness.world.wonder.WonderSites;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
 * Olsyippius, the citadel from the sea to the sky (docs/places/olsyippius.md, #2265). One per world, on a stack the
 * structure raises in deep water of the Frontier, where {@code WonderSites} chose. It is two structures drawn from one
 * plan ({@link OlsyippiusPlan}), each cut into a piece per chunk column:
 *
 * <ul>
 *   <li>{@code "part": "citadel"} in the overworld: harbour, stack, city and the spire up to the build limit;</li>
 *   <li>{@code "part": "crown"} in the Welkin: the spire from the Welkin's floor up and the crown's deck. Where the
 *   two dimensions overlap (the Welkin's floor to the overworld's top) both draw the same blocks, so a climber who
 *   passes through the cloud ({@code SkyCrossing}) comes out on the step they were on.</li>
 * </ul>
 */
public final class Olsyippius extends Structure {
    public static final String CITADEL = "citadel";
    public static final String CROWN_PART = "crown";
    public static final MapCodec<Olsyippius> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("part").forGetter(s -> s.part)
    ).apply(i, Olsyippius::new));

    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<Olsyippius>> TYPE =
            STRUCTURES.register("olsyippius", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("olsyippius", () -> Piece::new);

    /** The lowest block the Welkin holds, and one past the highest the overworld does. */
    static final int WELKIN_FLOOR = 272;
    static final int OVERWORLD_TOP = 320;

    final String part;

    public Olsyippius(StructureSettings settings, String part) {
        super(settings);
        this.part = part;
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        Optional<Site> found = WonderSites.olsyippius();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Site site = found.get();
        ChunkPos chunk = ctx.chunkPos();
        if (chunk.x != site.x() >> 4 || chunk.z != site.z() >> 4) {
            return Optional.empty();
        }
        boolean crown = CROWN_PART.equals(part);
        int reach = crown ? DECK + 2 : REACH;
        int minY = crown ? WELKIN_FLOOR : BED;
        int maxY = crown ? TOP : OVERWORLD_TOP - 1;
        long seed = ctx.seed() ^ (long) site.x() * 0x9E3779B97F4A7C15L ^ (long) site.z() * 0xC2B2AE3D27D4EB4FL;
        BlockPos origin = new BlockPos(site.x(), crown ? CROWN : QUAY, site.z());
        return Optional.of(new GenerationStub(origin, builder -> {
            for (int cx = (site.x() - reach) >> 4; cx <= (site.x() + reach) >> 4; cx++) {
                for (int cz = (site.z() - reach) >> 4; cz <= (site.z() + reach) >> 4; cz++) {
                    builder.addPiece(new Piece(crown, site, seed,
                            new BoundingBox(cx << 4, minY, cz << 4, (cx << 4) + 15, maxY, (cz << 4) + 15)));
                }
            }
        }));
    }

    /**
     * A wonder sites itself: {@code WonderSites} chose the one place it stands from the land and saved it, so the
     * biome at its start does not unsay it (a cave biome of another mod's under the Hardlands, an ocean round the
     * stack) and neither does the water there ({@code DryLand}, which is asked after the biome test this replaces and
     * would refuse the citadel for standing in the sea it is built in). #3460.
     */
    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext ctx) {
        return findGenerationPoint(ctx);
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    /** One chunk column's share of the citadel or of its crown. */
    public static final class Piece extends StructurePiece {
        private final boolean crown;
        private final Site site;
        private final long seed;

        Piece(boolean crown, Site site, long seed, BoundingBox tile) {
            super(PIECE.get(), 0, tile);
            this.crown = crown;
            this.site = site;
            this.seed = seed;
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(PIECE.get(), tag);
            this.crown = tag.getBoolean("crown");
            this.site = new Site(tag.getInt("x"), tag.getInt("z"), tag.getInt("bed"));
            this.seed = tag.getLong("seed");
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putBoolean("crown", crown);
            tag.putInt("x", site.x());
            tag.putInt("z", site.z());
            tag.putInt("bed", site.level());
            tag.putLong("seed", seed);
        }

        /** The stack's axis at the quay. */
        public BlockPos axis() {
            return new BlockPos(site.x(), QUAY, site.z());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            BoundingBox box = WonderBlocks.clip(chunkBox, getBoundingBox());
            BlockPos origin = new BlockPos(site.x(), 0, site.z());
            KeepCanvas c = new KeepCanvas(level, box, origin);
            int x0 = box.minX() - origin.getX();
            int z0 = box.minZ() - origin.getZ();
            if (!crown) {
                OlsyippiusStack.build(c, level, box, origin, x0, z0, seed);
                Capitals.lay(level, box, origin.above(CITY), OlsyippiusStack.STYLE, seed);
            }
            OlsyippiusSpire.build(c, x0, z0, crown);
            if (!crown) {
                for (int[] lift : LIFTS) {
                    RopeLiftBlocks.lay(level, new RopeLift(origin.getX(), origin.getZ(), lift[1], lift[0]),
                            OlsyippiusSpire.PALE, OlsyippiusSpire.PAVING, box);
                }
                OlsyippiusSpire.passages(c);
                OlsyippiusStack.seaGate(c, level, box, origin, seed);
            }
        }
    }
}
