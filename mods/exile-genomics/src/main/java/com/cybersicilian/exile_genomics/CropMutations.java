package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.genome.Breeding;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile.rules.genome.Mutation;
import com.cybersicilian.exile_core.compat.resonance.ResonanceNearby;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Crop mutations (#1013, design rules 3 and 4 of "Bees and genetics"): a ripe seed crop standing beside a crop of
 * another species may give one seed of a third species, when the crop kind's mutation table has that pair and every
 * condition holds where the crop grows. The rule and its bad-luck floor are {@link Mutation} and
 * {@link com.cybersicilian.exile.rules.genome.MutationLuck} (libs/exile-rules); the table is data
 * ({@link GenomeKind#mutations}). Conditions:
 * <ul>
 *   <li>{@code warmth:<band>} and {@code wetness:<band>}: the climate the crop grows in, its glass room's when it
 *   stands in one ({@link RoomClimates#nearby}), so a warm dry greenhouse can stand in for a hot dry land;</li>
 *   <li>{@code soil:<block id>}: the block under the crop;</li>
 *   <li>{@code resonance:<level>}: at least {@code level} x {@link #RESONANCE_PER_LEVEL} R of Resonance stored within
 *   {@link #RESONANCE_RADIUS} blocks of the crop (lanterns, coils, mana pools, Source jars; Exile Core's
 *   {@link ResonanceNearby}), up to level {@link #RESONANCE_MAX_LEVEL} (#3033).</li>
 * </ul>
 * Failed tries are counted per field (the chunk the crop stands in) and mutation, so each miss raises the next try's
 * chance there; a hit sets the count back to zero. The mutant seed carries the parents' offspring genes under its
 * new species, so a well-bred field gives a well-bred mutant.
 */
public final class CropMutations {
    /** R stored nearby per level of a {@code resonance:<level>} condition: a bucket of Liquid Resonance a level. */
    public static final int RESONANCE_PER_LEVEL = 1000, RESONANCE_MAX_LEVEL = 10;
    /** How far from the crop stored Resonance counts, in blocks (an Experience Lantern's own reach). */
    public static final double RESONANCE_RADIUS = 8;

    private CropMutations() {}

    /** Failed tries per mutation in one chunk; registered in {@link ExileGenomics}, saved only when it holds a count. */
    public static final class Tries {
        static final Codec<Tries> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(Tries::new, t -> t.byKey);
        static Supplier<AttachmentType<Tries>> type;

        private final Map<String, Integer> byKey = new HashMap<>();

        public Tries() {}

        private Tries(Map<String, Integer> saved) {
            byKey.putAll(saved);
        }

        boolean isEmpty() {
            return byKey.isEmpty();
        }
    }

    /** The key a mutation's tries are counted under: both parents in order, then the child. */
    static String key(Mutation m) {
        String a = m.parentA(), b = m.parentB();
        return (a.compareTo(b) <= 0 ? a + "+" + b : b + "+" + a) + ">" + m.child();
    }

    /** The conditions that hold for a crop at {@code pos}: its climate bands, its soil and each Resonance level reached. */
    public static Set<String> met(ServerLevel level, BlockPos pos) {
        RoomClimate.Reading r = RoomClimates.nearby(level, pos, level.canSeeSky(pos), RoomClimate.AVERAGE_SUN);
        Set<String> out = new HashSet<>();
        out.add("warmth:" + r.warmth().id());
        out.add("wetness:" + r.wetness().id());
        out.add("soil:" + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.below()).getBlock()));
        long levels = Math.min(RESONANCE_MAX_LEVEL, ResonanceNearby.held(level, pos, RESONANCE_RADIUS) / RESONANCE_PER_LEVEL);
        for (int n = 1; n <= levels; n++) out.add("resonance:" + n);
        return out;
    }

    /** The data's mutation table for crops, empty when the crop kind has none. */
    public static List<Mutation> table(ServerLevel level) {
        return GenomeKind.get(level.registryAccess(), GenomeKind.CROP).map(GenomeKind::mutations).orElse(List.of());
    }

    /**
     * One harvest of the ripe seed crop {@code crop} at {@code pos}: each mutation in {@code table} between its species
     * and a neighbour's (north, south, east, west) is tried once; the first hit gives its seed. Empty when nothing
     * mutates. A mutation whose child block is not in the game is skipped and not counted.
     */
    public static Optional<ItemStack> roll(ServerLevel level, BlockPos pos, GeneSet set, Genome crop, List<Mutation> table,
                                           RandomGenerator random) {
        if (table.isEmpty()) return Optional.empty();
        Set<String> met = null;
        Set<String> tried = new HashSet<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            BlockState ns = level.getBlockState(n);
            if (!CropGenetics.bred(level, ns)) continue;
            String other = CropGenetics.species(ns);
            if (other.equals(crop.species())) continue;
            for (Mutation m : table) {
                if (!m.matches(crop.species(), other) || !tried.add(key(m))) continue;
                Optional<Block> child = childBlock(m);
                if (child.isEmpty()) continue;
                Optional<Genome> father = CropGenetics.genomeAt(level, n, ns);
                if (father.isEmpty()) continue;
                if (met == null) met = met(level, pos);
                if (!m.unmet(met).isEmpty()) continue;   // a condition unmet is no try at all
                int failures = failures(level, pos, m);
                if (m.attempt(met, failures, random).isEmpty()) {
                    setFailures(level, pos, m, failures + 1);
                    continue;
                }
                setFailures(level, pos, m, 0);
                Genome kid = Breeding.offspring(set, crop, father.get(), random);
                Genome mutant = set.clean(new Genome(m.child(), kid.genes()));
                BlockState childState = child.get().defaultBlockState();
                ItemStack seed = new ItemStack(CropGenetics.seedItem(level, pos, childState));
                if (seed.isEmpty()) continue;
                return Optional.of(CropGenetics.withGenome(seed, mutant));
            }
        }
        return Optional.empty();
    }

    static Optional<Block> childBlock(Mutation m) {
        ResourceLocation id = ResourceLocation.tryParse(m.child());
        return id == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(id);
    }

    public static int failures(ServerLevel level, BlockPos pos, Mutation m) {
        LevelChunk c = level.getChunkAt(pos);
        AttachmentType<Tries> t = Tries.type.get();
        return c.hasData(t) ? c.getData(t).byKey.getOrDefault(key(m), 0) : 0;
    }

    public static void setFailures(ServerLevel level, BlockPos pos, Mutation m, int n) {
        LevelChunk c = level.getChunkAt(pos);
        AttachmentType<Tries> t = Tries.type.get();
        if (n <= 0) {
            if (c.hasData(t) && c.getData(t).byKey.remove(key(m)) != null) c.setUnsaved(true);
            return;
        }
        c.getData(t).byKey.put(key(m), n);
        c.setUnsaved(true);
    }
}
