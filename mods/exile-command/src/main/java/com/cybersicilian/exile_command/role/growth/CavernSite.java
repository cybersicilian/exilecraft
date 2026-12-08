package com.cybersicilian.exile_command.role.growth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Where in the deep a cavern settlement stands (#2661, docs/cavern-towns.md § The site). The builder's three needs read
 * underground: <b>water</b> (an aquifer, an underground lake, a pool at or near the floor), a <b>crossing</b> (three or
 * more passages meeting at the site, or a chasm with floor again on its far side, narrow enough to span) and
 * <b>shelter</b> (a delve-ruin nearby: any structure set in {@link Settings#shelterFrom}). A steading needs one, a
 * hamlet two, a hub all three. A few spots round the placement point are scored on real cave floors and the best is
 * taken; with no cave floor or too few needs met the start gives up. A site within {@link Settings#clearChunks} of
 * another settlement's placement ({@link Settings#clearOf}) is refused, so two towns never claim one 96-block column
 * ({@code TownGround}). The scoring reads a {@link Rock}, so it runs on generation noise or on a test's own rock.
 */
public final class CavernSite {
    /** Spots tried round the placement point, the middle first: ties go to the nearer. */
    static final int SPREAD = 32;
    static final int[][] SPOTS = {{0, 0}, {SPREAD, 0}, {-SPREAD, 0}, {0, SPREAD}, {0, -SPREAD}};
    /** The ring a crossing is read on: this many spokes this far out, and three passages make a crossing. */
    static final int RING = 12, SPOKES = 16, PASSAGES = 3;
    /** A spoke whose floor falls this far is a chasm; it is spannable when floor comes back as far again beyond it. */
    static final int DROP = 8;
    /** Water this far under or over the floor counts. */
    static final int WATER_BELOW = 6, WATER_ABOVE = 10;
    /** A delve-ruin within this many chunks shelters the site. */
    static final int SHELTER_CHUNKS = 4;

    enum Cell { OPEN, WATER, LAVA, SOLID }

    /** The rock as the site reads it. */
    @FunctionalInterface
    public interface Rock {
        Cell at(int x, int y, int z);
    }

    /**
     * A cavern structure's site settings: the floor band, the settlement sets it keeps clear of and how far, and the
     * delve-ruin sets that shelter it. Defaults are the overworld's deepslate band. A layer with a roof of its own (the
     * Undergarden, #2662) sets {@code ceiling}: the floor is read down from {@code max_floor} as it stands, not
     * {@link CavernPiece#ROOF} under the world's surface (which there is the layer's roof), and no stair is cut up to it;
     * the town is reached the way the layer is. {@code sun_scale} is how many surface blocks one block here stands under
     * (the Undergarden 4), for the lamp-day's local sun ({@link LampDay}). {@code ruin_hall}: a hub carves its own
     * delve-ruin hall ({@link CavernPiece.Kind#HALL}), so it counts as sheltered where no ruin set is placed yet.
     * {@code wall} and {@code paving} are the layer's own rock for the sealed walls and the floor.
     */
    public record Settings(int minFloor, int maxFloor, List<ResourceLocation> clearOf, int clearChunks, List<ResourceLocation> shelterFrom,
                           boolean ceiling, int sunScale, boolean ruinHall, BlockState wall, BlockState paving) {
        public static final Settings DEFAULT = new Settings(CavernPiece.LOWEST, CavernPiece.HIGHEST, List.of(), 6, List.of(),
                false, 1, false, DEFAULT_WALL, DEFAULT_PAVING);
        public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("min_floor", CavernPiece.LOWEST).forGetter(Settings::minFloor),
                Codec.INT.optionalFieldOf("max_floor", CavernPiece.HIGHEST).forGetter(Settings::maxFloor),
                ResourceLocation.CODEC.listOf().optionalFieldOf("clear_of", List.of()).forGetter(Settings::clearOf),
                Codec.INT.optionalFieldOf("clear_chunks", 6).forGetter(Settings::clearChunks),
                ResourceLocation.CODEC.listOf().optionalFieldOf("shelter_from", List.of()).forGetter(Settings::shelterFrom),
                Codec.BOOL.optionalFieldOf("ceiling", false).forGetter(Settings::ceiling),
                Codec.intRange(1, 16).optionalFieldOf("sun_scale", 1).forGetter(Settings::sunScale),
                Codec.BOOL.optionalFieldOf("ruin_hall", false).forGetter(Settings::ruinHall),
                BlockState.CODEC.optionalFieldOf("wall", DEFAULT_WALL).forGetter(Settings::wall),
                BlockState.CODEC.optionalFieldOf("paving", DEFAULT_PAVING).forGetter(Settings::paving)
        ).apply(i, Settings::new));
    }

    static final BlockState DEFAULT_WALL = Blocks.DEEPSLATE.defaultBlockState(), DEFAULT_PAVING = Blocks.COBBLED_DEEPSLATE.defaultBlockState();

    /**
     * Which needs a site meets, and whether lava or magma lies near its floor ({@code heat}: not a need, a draw for the
     * Runehands and kobolds, #2662). {@link #marks} packs them for the town's book; {@link DeepPeoples} weighs by them.
     */
    public record Score(boolean water, boolean crossing, boolean shelter, boolean heat) {
        public static final int WATER = 1, CROSSING = 2, SHELTER = 4, HEAT = 8;

        public Score(boolean water, boolean crossing, boolean shelter) {
            this(water, crossing, shelter, false);
        }

        int count() {
            return (water ? 1 : 0) + (crossing ? 1 : 0) + (shelter ? 1 : 0);
        }

        boolean enough(Settlements.Size size) {
            return count() >= needs(size) && (size != Settlements.Size.HUB || shelter);
        }

        public int marks() {
            return (water ? WATER : 0) | (crossing ? CROSSING : 0) | (shelter ? SHELTER : 0) | (heat ? HEAT : 0);
        }
    }

    /** The spot taken: where the settlement stands, the floor it stands on and what it scored. */
    public record Pick(int x, int z, int floor, Score score) {
    }

    private CavernSite() {
    }

    static int needs(Settlements.Size size) {
        return switch (size) {
            case STEADING -> 1;
            case HAMLET -> 2;
            case HUB -> 3;
        };
    }

    /**
     * The chamber a size widens its cave to at least, across (0: the cave as the buildings need it). A hub's is no box:
     * it carves its hall by {@link HubHollow} (#2662), about {@link HubHollow#ACROSS} across.
     */
    static int span(Settlements.Size size) {
        return size == Settlements.Size.HAMLET ? 40 : 0;
    }

    /**
     * The best spot round ({@code x}, {@code z}) meeting enough needs, or empty. {@code top} gives the highest floor a
     * column may have (under its roof of rock); {@code lo} is the lowest.
     */
    static Optional<Pick> choose(Rock rock, int x, int z, int lo, IntBinaryOperator top, Settlements.Size size, boolean shelter) {
        Pick best = null;
        for (int[] d : SPOTS) {
            int sx = x + d[0], sz = z + d[1];
            OptionalInt floor = floor(rock, sx, sz, lo, top.applyAsInt(sx, sz));
            if (floor.isEmpty()) continue;
            Score s = score(rock, sx, floor.getAsInt(), sz, shelter);
            if (s.enough(size) && (best == null || s.count() > best.score().count())) best = new Pick(sx, sz, floor.getAsInt(), s);
        }
        return Optional.ofNullable(best);
    }

    /** The first cave floor going down the column from {@code hi} to {@code lo}: two open blocks over solid rock. */
    static OptionalInt floor(Rock rock, int x, int z, int lo, int hi) {
        for (int y = hi; y >= lo; y--) {
            if (rock.at(x, y, z) == Cell.OPEN && rock.at(x, y + 1, z) == Cell.OPEN && rock.at(x, y - 1, z) == Cell.SOLID) return OptionalInt.of(y);
        }
        return OptionalInt.empty();
    }

    static Score score(Rock rock, int x, int floor, int z, boolean shelter) {
        int[] spokes = new int[SPOKES];
        boolean water = wet(rock, x, floor, z) || wet(rock, x + RING / 2, floor, z) || wet(rock, x - RING / 2, floor, z)
                || wet(rock, x, floor, z + RING / 2) || wet(rock, x, floor, z - RING / 2);
        boolean heat = hot(rock, x, floor, z);
        boolean chasm = false;
        for (int i = 0; i < SPOKES; i++) {
            double a = 2 * Math.PI * i / SPOKES, cos = Math.cos(a), sin = Math.sin(a);
            int px = x + (int) Math.round(cos * RING), pz = z + (int) Math.round(sin * RING);
            spokes[i] = spoke(rock, px, floor, pz);
            water |= wet(rock, px, floor, pz);
            heat |= hot(rock, px, floor, pz);
            if (spokes[i] == DROP) {
                int fx = x + (int) Math.round(cos * RING * 2), fz = z + (int) Math.round(sin * RING * 2);
                chasm |= spoke(rock, fx, floor, fz) == 1;
            }
        }
        return new Score(water, chasm || passages(spokes) >= PASSAGES, shelter, heat);
    }

    /** What a spoke finds near the floor's height: 1, a floor to walk on; {@link #DROP}, a fall; 0, rock. */
    static int spoke(Rock rock, int x, int floor, int z) {
        for (int dy = -2; dy <= 2; dy++) {
            int y = floor + dy;
            if (rock.at(x, y, z) != Cell.OPEN || rock.at(x, y + 1, z) != Cell.OPEN) continue;
            if (rock.at(x, y - 1, z) == Cell.SOLID) return 1;
            boolean falls = true;
            for (int d = y - 1; d >= floor - DROP && falls; d--) falls = rock.at(x, d, z) == Cell.OPEN;
            if (falls) return DROP;
        }
        return 0;
    }

    /** Runs of walkable spokes round the ring, each a passage leaving the site; a ring all open is one cavern, not a crossing. */
    static int passages(int[] spokes) {
        int runs = 0;
        for (int i = 0; i < spokes.length; i++) {
            if (spokes[i] == 1 && spokes[(i + spokes.length - 1) % spokes.length] != 1) runs++;
        }
        return runs == 0 && spokes.length > 0 && spokes[0] == 1 ? 1 : runs;
    }

    static boolean wet(Rock rock, int x, int floor, int z) {
        for (int y = floor - WATER_BELOW; y <= floor + WATER_ABOVE; y++) if (rock.at(x, y, z) == Cell.WATER) return true;
        return false;
    }

    /** Lava from {@link #WATER_BELOW} under to the floor's height at a spot: the heat the Runehands settle by (#2662). */
    static boolean hot(Rock rock, int x, int floor, int z) {
        for (int y = floor - WATER_BELOW; y <= floor + 2; y++) if (rock.at(x, y, z) == Cell.LAVA) return true;
        return false;
    }

    /** The rock as generation noise lays it (caves and aquifers, before carvers), one column read per spot and kept. */
    static Rock noise(ChunkGenerator gen, LevelHeightAccessor height, RandomState noise) {
        Map<Long, NoiseColumn> columns = new HashMap<>();
        return (x, y, z) -> {
            BlockState s = columns.computeIfAbsent(ChunkPos.asLong(x, z), k -> gen.getBaseColumn(x, z, height, noise)).getBlock(y);
            if (s.isAir()) return Cell.OPEN;
            if (s.getFluidState().is(FluidTags.WATER)) return Cell.WATER;
            if (s.getFluidState().is(FluidTags.LAVA)) return Cell.LAVA;
            return Cell.SOLID;
        };
    }

    /**
     * Whether any of these structure sets may place a structure within {@code chunks} of the start's chunk. Read from
     * the sets' random spreads by the seed alone (no chunk is generated): their potential chunk and their frequency, not
     * the ground checks of the structure itself, so it errs toward "yes". Sets that are not random spreads, or not
     * installed, are passed over.
     */
    static boolean near(Structure.GenerationContext ctx, List<ResourceLocation> sets, int chunks) {
        if (sets.isEmpty()) return false;
        var registry = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        ChunkPos c = ctx.chunkPos();
        for (ResourceLocation id : sets) {
            StructureSet set = registry.get(id);
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement p) || p.spacing() <= 0) continue;
            int s = p.spacing();
            for (int rx = Math.floorDiv(c.x - chunks, s); rx <= Math.floorDiv(c.x + chunks, s); rx++) {
                for (int rz = Math.floorDiv(c.z - chunks, s); rz <= Math.floorDiv(c.z + chunks, s); rz++) {
                    ChunkPos at = p.getPotentialStructureChunk(ctx.seed(), rx * s, rz * s);
                    if (Math.abs(at.x - c.x) <= chunks && Math.abs(at.z - c.z) <= chunks
                            && p.applyAdditionalChunkRestrictions(at.x, at.z, ctx.seed())) return true;
                }
            }
        }
        return false;
    }
}
