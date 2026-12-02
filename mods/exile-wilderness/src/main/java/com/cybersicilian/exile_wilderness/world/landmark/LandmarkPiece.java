package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A landmark's single piece. It carries the landmark's generated identity (name, founder, keeper) so the structure,
 * its lore book, the discovery title and the map all agree.
 */
public final class LandmarkPiece extends StructurePiece {
    final LandmarkKind kind;
    final BlockPos origin;
    final long seed;
    final Direction facing;
    final String name;
    final String founder;
    final String keeper;

    /**
     * Titles a landmark from where it stands (its region, peak or river; world/places), or returns null to keep its
     * kind's own titles. Given the kind's id, the origin, the landmark's own culture name and a seeded draw.
     */
    public interface Siting {
        String title(String kind, BlockPos origin, String ownName, long draw);
    }

    LandmarkPiece(LandmarkKind kind, BlockPos origin, long seed) {
        this(kind, origin, seed, null, null);
    }

    LandmarkPiece(LandmarkKind kind, BlockPos origin, long seed, Direction fixed) {
        this(kind, origin, seed, fixed, null);
    }

    /** With a fixed facing (the build command; null draws one from the seed, as generation does) and a siting. */
    LandmarkPiece(LandmarkKind kind, BlockPos origin, long seed, Direction fixed, Siting siting) {
        super(Landmarks.PIECE.get(), 0, kind.box(origin));
        this.kind = kind;
        this.origin = origin;
        this.seed = seed;
        RandomSource rnd = RandomSource.create(seed);
        Direction drawn = Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
        this.facing = fixed == null ? drawn : fixed;
        String place = LandmarkNames.name(kind.culture, rnd);
        String own = String.format(kind.titles.get(rnd.nextInt(kind.titles.size())), place);
        // Announced landmarks take their title from their site when it has one; the draw order stays the same, so
        // founder and keeper don't change with it.
        String sited = siting == null || !kind.announce ? null : siting.title(kind.id, origin, place, seed ^ 0x517EL);
        this.name = sited != null ? sited : LandmarkNames.claim("landmark:" + kind.id + ":" + origin.getX() + "," + origin.getZ(),
                own, kind.culture, kind.titles, seed);
        this.founder = LandmarkNames.person(kind.culture, rnd);
        this.keeper = LandmarkNames.person(kind.culture, rnd);
    }

    public LandmarkPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Landmarks.PIECE.get(), tag);
        LandmarkKind k = LandmarkKind.byId(tag.getString("kind"));
        this.kind = k == null ? LandmarkKind.OBSERVATORY : k;
        this.origin = BlockPos.of(tag.getLong("origin"));
        this.seed = tag.getLong("seed");
        this.facing = Direction.from2DDataValue(tag.getInt("facing"));
        this.name = tag.getString("name");
        this.founder = tag.getString("founder");
        this.keeper = tag.getString("keeper");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("kind", kind.id);
        tag.putLong("origin", origin.asLong());
        tag.putLong("seed", seed);
        tag.putInt("facing", facing.get2DDataValue());
        tag.putString("name", name);
        tag.putString("founder", founder);
        tag.putString("keeper", keeper);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        // A fresh random from the landmark's own seed: every chunk replays the same decisions and lays its share.
        kind.builder.build(this, new Placer(level, generator, chunkBox, origin, facing), RandomSource.create(seed ^ 0x5EEDL));
    }

    /** Builds the whole landmark at once in a live world, on the ground that is really there (the build command). */
    void buildLive(WorldGenLevel level, ChunkGenerator generator) {
        BoundingBox box = getBoundingBox();
        kind.builder.build(this, new Placer(level, generator, Placer.Ground.live(level), box, origin, facing), RandomSource.create(seed ^ 0x5EEDL));
    }

    public String name() {
        return name;
    }

    public LandmarkKind kind() {
        return kind;
    }

    public BlockPos origin() {
        return origin;
    }

    /** The compass direction from here to the Sunken Foundry at (0, 0), for lore that points the way. */
    public String towardFoundry() {
        // Angle of the vector to (0, 0): 0 = south (+z), 90 = east (+x).
        double a = Math.toDegrees(Math.atan2(-origin.getX(), -origin.getZ()));
        String[] dirs = {"south", "south-east", "east", "north-east", "north", "north-west", "west", "south-west"};
        return dirs[Math.floorMod((int) Math.round(a / 45.0), 8)];
    }
}
