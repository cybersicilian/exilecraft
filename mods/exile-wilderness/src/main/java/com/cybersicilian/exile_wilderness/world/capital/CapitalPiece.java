package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.city.CityPlan;
import net.minecraft.core.BlockPos;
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
 * One chunk's share of a capital. Every piece carries the whole city's identity (style, seed, centre, name), replans
 * the city from it ({@link Capitals#plan}) and lays what falls in its own chunk: ground, wall, towers, buildings,
 * rooms and their people.
 */
public final class CapitalPiece extends StructurePiece {
    final String style;
    final long seed;
    final BlockPos origin;
    final String name;
    /** What the history left on the seat the city stands on (#3121); none without a history. */
    final com.cybersicilian.exile_wilderness.city.CityHistory history;

    CapitalPiece(String style, long seed, BlockPos origin, String name, BoundingBox tile) {
        this(style, seed, origin, name, tile, com.cybersicilian.exile_wilderness.city.CityHistory.NONE);
    }

    CapitalPiece(String style, long seed, BlockPos origin, String name, BoundingBox tile,
                 com.cybersicilian.exile_wilderness.city.CityHistory history) {
        super(Capitals.PIECE.get(), 0, tile);
        this.style = style;
        this.seed = seed;
        this.origin = origin;
        this.name = name;
        this.history = history;
    }

    public CapitalPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Capitals.PIECE.get(), tag);
        this.style = tag.getString("style");
        this.seed = tag.getLong("seed");
        this.origin = BlockPos.of(tag.getLong("origin"));
        this.name = tag.getString("name");
        this.history = CityScars.load(tag.getCompound("history"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("style", style);
        tag.putLong("seed", seed);
        tag.putLong("origin", origin.asLong());
        tag.putString("name", name);
        if (!history.none()) tag.put("history", CityScars.save(history));
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        CityPlan plan = Capitals.plan(style, seed);
        if (plan == null) {
            return;
        }
        CityCanvas canvas = new CityCanvas(level, chunkBox, origin, seed,
                com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator.living(generator) ? CityRoofs.local(style, seed) : null);
        CityGround.lay(canvas, plan);
        CityWalls.raise(canvas, plan);
        // Each building stands on its own terrace's ground (floorY; 0 in a city on one level).
        // A templated building (#3415) is its own piece of the start (CapitalTemplates); nothing is built here.
        plan.buildings().stream().filter(b -> !b.kind().templated())
                .forEach(b -> new CityMason(canvas.lift(b.floorY()), plan).build(b));
        plan.buildings().stream().filter(b -> !b.kind().templated())
                .forEach(b -> new CityInterior(canvas.lift(b.floorY()), plan).furnish(b));
        CityScars.lay(canvas, plan, history);   // the seat's history: a ruined quarter, a memorial, the crypt (#3121)
    }

    /** The city's name: "Ashford, Seat of the Crown". */
    public String name() {
        return name;
    }

    /** The style (settler, hollowed, starwatch), the kind the map records it as. */
    public String style() {
        return style;
    }

    /** The city's centre on its levelled ground. */
    public BlockPos origin() {
        return origin;
    }
}
