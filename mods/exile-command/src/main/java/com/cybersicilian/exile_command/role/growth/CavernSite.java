package com.cybersicilian.exile_command.role.growth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Where in the deep a cavern settlement stands (#2661, docs/cavern-towns.md § The site). The builder's three needs read
 * underground: <b>water</b> (an aquifer, an underground lake, a pool at or near the floor), a <b>crossing</b> (three or
 * more passages meeting at the site, or a chasm with floor again on its far side, narrow enough to span) and
 * <b>shelter</b> (a delve-ruin nearby: any structure set in {@link Settings#shelterFrom}). A steading needs one, a
 * hamlet two, a hub all three. The spots round the placement point are scored on real cave floors and the best is
 * taken ({@link SiteScore}, shared with the surface, #2756); with no cave floor or too few needs met the start gives up. A site within {@link Settings#clearChunks} of
 * another settlement's placement ({@link Settings#clearOf}) is refused, so two towns never claim one 96-block column
 * ({@code TownGround}). The scoring reads a {@link Rock}, so it runs on generation noise or on a test's own rock.
 */
public final class CavernSite {
    /** The ring a crossing is read on: this many spokes this far out, and three passages make a crossing. */
    static final int RING = 12, SPOKES = 16, PASSAGES = 3;
    /** A spoke whose floor falls this far is a chasm; it is spannable when floor comes back as far again beyond it. */
    static final int DROP = 8;
    /** Water this far under or over the floor counts. */
    static final int WATER_BELOW = 6, WATER_ABOVE = 10;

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

    private CavernSite() {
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
    static Optional<SiteScore.Pick> choose(Rock rock, int x, int z, int lo, IntBinaryOperator top, Settlements.Size size, boolean shelter) {
        return SiteScore.choose(x, z, size, (sx, sz) -> {
            OptionalInt floor = floor(rock, sx, sz, lo, top.applyAsInt(sx, sz));
            return floor.isEmpty() ? null : new SiteScore.Pick(sx, sz, floor.getAsInt(), score(rock, sx, floor.getAsInt(), sz, shelter));
        });
    }

    /**
     * A cavern town's ground at generation (#2847). Its chamber ({@link CavernPiece#chamber}) is cut round the buildings,
     * levelled and paved at {@code floor}, so every lot stands on that floor, filled, whatever the cave's own floor did
     * there; what the chamber cannot cut is the roof over it. {@code keep} gives, per column, the lowest block that must
     * stay whole (a layer's own roof, or the rock under the ground over the town): a building's top, with the chamber's
     * headroom and roof over it ({@link CavernPiece#CLEAR}), must stay under it ({@link TownPlan#origin}).
     */
    static TownPlan.Ground ground(int floor, IntBinaryOperator keep) {
        return new TownPlan.Ground() {
            @Override
            public int surface(int x, int z) {
                return floor;
            }

            @Override
            public boolean wet(int x, int z) {
                return false;
            }

            @Override
            public int roof(int x, int z) {
                return keep.applyAsInt(x, z) - CavernPiece.CLEAR - 1;
            }
        };
    }

    /** The first cave floor going down the column from {@code hi} to {@code lo}: two open blocks over solid rock. */
    static OptionalInt floor(Rock rock, int x, int z, int lo, int hi) {
        for (int y = hi; y >= lo; y--) {
            if (rock.at(x, y, z) == Cell.OPEN && rock.at(x, y + 1, z) == Cell.OPEN && rock.at(x, y - 1, z) == Cell.SOLID) return OptionalInt.of(y);
        }
        return OptionalInt.empty();
    }

    static SiteScore.Score score(Rock rock, int x, int floor, int z, boolean shelter) {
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
        return new SiteScore.Score(water, chasm || SiteScore.passages(spokes) >= PASSAGES, shelter, heat);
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
}
