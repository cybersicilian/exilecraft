package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile.rules.genome.Landrace;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Crops on the one genome (#54). Every {@link CropBlock} in {@code #minecraft:crops} carries genes, except those in
 * {@code #exile_genomics:no_genes} and those of the mods the crop kind excludes. Its species is its block id. Seed crops cross with the neighbours they stand beside;
 * crops in {@code #exile_genomics:clonal} (potatoes, carrots: planted from the crop itself) come up as exact copies.
 * Gene-less seed is a landrace of the place it is planted ({@link Landrace}).
 */
public final class CropGenetics {
    public static final TagKey<Block> NO_GENES = TagKey.create(Registries.BLOCK, id("no_genes"));
    public static final TagKey<Item> CLONAL = TagKey.create(Registries.ITEM, id("clonal"));
    /** The stats and traits the crop kind's alleles name (data/exile_genomics/exile_genomics/kind/crop.json). */
    public static final String YIELD = "yield", GROWTH = "growth", FROST_HARDY = "frost_hardy", DROUGHT_HARDY = "drought_hardy",
            SAVOURY = "savoury";

    private CropGenetics() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, path);
    }

    /** Whether the crop carries genes: a crop block, not in {@link #NO_GENES}, from a mod the crop kind doesn't exclude. */
    public static boolean bred(Level level, BlockState state) {
        if (!(state.getBlock() instanceof CropBlock) || !state.is(BlockTags.CROPS) || state.is(NO_GENES)) return false;
        String ns = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
        return GenomeKind.get(level.registryAccess(), GenomeKind.CROP).map(k -> !k.excludeNamespaces().contains(ns)).orElse(false);
    }

    public static String species(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    public static Item seedItem(LevelReader level, BlockPos pos, BlockState state) {
        return state.getBlock().getCloneItemStack(level, pos, state).getItem();
    }

    public static boolean clonal(Item seed) {
        return seed.builtInRegistryHolder().is(CLONAL);
    }

    public static boolean mature(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    /** The crop gene set from the level's data; empty when no data defines it (then crops carry no genes). */
    public static Optional<GeneSet> set(Level level) {
        return GenomeKind.get(level.registryAccess(), GenomeKind.CROP).map(GenomeKind::set);
    }

    public static Optional<Genome> seedGenome(ItemStack stack) {
        return Optional.ofNullable(stack.get(ExileGenomics.GENOME.get()));
    }

    /** Puts {@code genome} on the stack; a named line also names the stack, so a line reads as its name in hand. */
    public static ItemStack withGenome(ItemStack stack, Genome genome) {
        stack.set(ExileGenomics.GENOME.get(), genome);
        genome.line().ifPresent(l -> stack.set(DataComponents.CUSTOM_NAME, Component.literal(l)));
        return stack;
    }

    /** A landrace of {@code species} rolled from the climate at {@code pos}. */
    public static Genome landrace(ServerLevel level, BlockPos pos, String species, GeneSet set, RandomGenerator random) {
        GenomeKind kind = GenomeKind.get(level.registryAccess(), GenomeKind.CROP).orElseThrow();
        return Landrace.roll(set, species, kind.weightsFor(RoomClimates.outdoor(level, pos)), random);
    }

    /**
     * The genome of the crop at {@code pos}: the one recorded when it was planted, or, for a crop planted without
     * genes (worldgen, a villager, a stale record of another species), a landrace rolled now and recorded.
     */
    public static Optional<Genome> genomeAt(ServerLevel level, BlockPos pos, BlockState state) {
        if (!bred(level, state)) return Optional.empty();
        Optional<GeneSet> set = set(level);
        if (set.isEmpty()) return Optional.empty();
        String species = species(state);
        Optional<Genome> stored = PlantedGenes.get(level, pos).filter(g -> g.species().equals(species));
        if (stored.isPresent()) return stored;
        Genome rolled = landrace(level, pos, species, set.get(), random(level.random));
        PlantedGenes.put(level, pos, rolled);
        return Optional.of(rolled);
    }

    /** Records the genes of a seed just planted at {@code pos}; a seed named at the anvil names its line. */
    public static void planted(ServerLevel level, BlockPos pos, BlockState state, ItemStack seed) {
        Optional<GeneSet> set = set(level);
        if (!bred(level, state) || set.isEmpty()) return;
        String species = species(state);
        Genome g = seedGenome(seed).filter(s -> s.species().equals(species))
                .orElseGet(() -> landrace(level, pos, species, set.get(), random(level.random)));
        Component name = seed.get(DataComponents.CUSTOM_NAME);
        if (name != null) g = g.named(name.getString());
        PlantedGenes.put(level, pos, set.get().clean(g));
    }

    /** Minecraft's random as the rules' {@link RandomGenerator}. */
    public static RandomGenerator random(RandomSource source) {
        return new RandomGenerator() {
            @Override public long nextLong() { return source.nextLong(); }
            @Override public boolean nextBoolean() { return source.nextBoolean(); }
            @Override public double nextDouble() { return source.nextDouble(); }
        };
    }

    /** {@code x} rounded up or down at random, keeping its mean: 2.4 is 3 two times in five. */
    public static int stochastic(double x, RandomSource random) {
        int floor = (int) Math.floor(x);
        return floor + (random.nextDouble() < x - floor ? 1 : 0);
    }
}
