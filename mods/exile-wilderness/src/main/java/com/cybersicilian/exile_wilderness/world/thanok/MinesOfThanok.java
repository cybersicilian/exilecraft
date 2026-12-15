package com.cybersicilian.exile_wilderness.world.thanok;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan.Part;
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
 * The Mines of Thanok (docs/places/mines-of-thanok.md, #2267): the forge-city in the cavern the terrain carves
 * ({@link ThanokCavern}). One per world, under the Hardlands, where {@code WonderSites} chose. The cavern is wider than
 * one start reaches, so each part is a structure of its own ({@code "part"}: forge_floor, gilded_hall, warrens,
 * galleries, pithead), placed by {@code exile_wilderness:wonder} at its offset from the cavern's middle, and cut into
 * one piece per chunk column ({@link Piece}); each draws its own share from {@link ThanokPlan}.
 */
public final class MinesOfThanok extends Structure {
    public static final MapCodec<MinesOfThanok> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("part").forGetter(s -> s.part)
    ).apply(i, MinesOfThanok::new));

    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<MinesOfThanok>> TYPE =
            STRUCTURES.register("mines_of_thanok", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("mines_of_thanok", () -> Piece::new);

    /** How high the Pithead's sheds and tower stand over its ground. */
    static final int PITHEAD_HIGH = 18;

    final String part;

    public MinesOfThanok(StructureSettings settings, String part) {
        super(settings);
        this.part = part;
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        Optional<Site> found = WonderSites.thanok();
        Optional<Part> which = Part.byId(part);
        if (found.isEmpty() || which.isEmpty()) {
            return Optional.empty();
        }
        Site site = found.get();
        Part p = which.get();
        int sx = site.x() + p.dx;
        int sz = site.z() + p.dz;
        ChunkPos chunk = ctx.chunkPos();
        if (chunk.x != sx >> 4 || chunk.z != sz >> 4) {
            return Optional.empty();
        }
        // The Pithead stands on the mountain over the lift: its ground is the land there.
        int ground = p != Part.PITHEAD ? 0 : Math.max(ThanokPlan.CENTRE_Y + site.level() + 8, ctx.chunkGenerator()
                .getFirstOccupiedHeight(sx, sz, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState()) + 1);
        int top = p == Part.PITHEAD ? ground + PITHEAD_HIGH : p.maxY;
        long seed = ctx.seed() ^ (long) site.x() * 0x9E3779B97F4A7C15L ^ (long) site.z() * 0xC2B2AE3D27D4EB4FL;
        BlockPos origin = new BlockPos(sx, p == Part.PITHEAD ? ground : ThanokPlan.FLOOR, sz);
        return Optional.of(new GenerationStub(origin, builder -> {
            Rect a = p.area;
            for (int cx = (site.x() + a.minX()) >> 4; cx <= (site.x() + a.maxX()) >> 4; cx++) {
                for (int cz = (site.z() + a.minZ()) >> 4; cz <= (site.z() + a.maxZ()) >> 4; cz++) {
                    builder.addPiece(new Piece(p, site, ground, seed,
                            new BoundingBox(cx << 4, p.minY, cz << 4, (cx << 4) + 15, top, (cz << 4) + 15)));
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

    /** One chunk column's share of one part of the mines. */
    public static final class Piece extends StructurePiece {
        private final Part part;
        private final Site site;
        /** The Pithead's ground (where you stand); unused by the parts in the cavern. */
        private final int ground;
        private final long seed;

        Piece(Part part, Site site, int ground, long seed, BoundingBox tile) {
            super(PIECE.get(), 0, tile);
            this.part = part;
            this.site = site;
            this.ground = ground;
            this.seed = seed;
        }

        public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
            super(PIECE.get(), tag);
            this.part = Part.byId(tag.getString("part")).orElse(Part.FORGE_FLOOR);
            this.site = new Site(tag.getInt("x"), tag.getInt("z"), tag.getInt("height"));
            this.ground = tag.getInt("ground");
            this.seed = tag.getLong("seed");
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putString("part", part.id());
            tag.putInt("x", site.x());
            tag.putInt("z", site.z());
            tag.putInt("height", site.level());
            tag.putInt("ground", ground);
            tag.putLong("seed", seed);
        }

        /** The part this piece is a share of ("forge_floor", "gilded_hall", ...). */
        public String part() {
            return part.id();
        }

        /** The cavern's middle at its floor. */
        public BlockPos middle() {
            return new BlockPos(site.x(), ThanokPlan.FLOOR, site.z());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            BoundingBox box = WonderBlocks.clip(chunkBox, getBoundingBox());
            BlockPos origin = new BlockPos(site.x(), 0, site.z());
            Mason m = new Mason(level, box, origin, new KeepCanvas(level, box, origin), seed);
            switch (part) {
                case FORGE_FLOOR -> ThanokForgeFloor.build(m);
                case GILDED_HALL -> ThanokHall.build(m);
                case WARRENS -> ThanokWarrens.build(m);
                case GALLERIES -> ThanokGalleries.build(m);
                case PITHEAD -> ThanokPithead.build(m, ground);
            }
        }
    }

    /**
     * What a part's builder draws with: the chunk's share of the piece, the cavern's middle (so x and z are the plan's
     * and y the world's), and the canvas clipped to it.
     */
    record Mason(WorldGenLevel level, BoundingBox box, BlockPos origin, KeepCanvas canvas, long seed) {
        int x0() {
            return box.minX() - origin.getX();
        }

        int x1() {
            return box.maxX() - origin.getX();
        }

        int z0() {
            return box.minZ() - origin.getZ();
        }

        int z1() {
            return box.maxZ() - origin.getZ();
        }

        BlockPos world(int x, int y, int z) {
            return origin.offset(x, y, z);
        }

        boolean touches(int minX, int maxX, int minZ, int maxZ) {
            return maxX >= x0() && minX <= x1() && maxZ >= z0() && minZ <= z1();
        }
    }
}
