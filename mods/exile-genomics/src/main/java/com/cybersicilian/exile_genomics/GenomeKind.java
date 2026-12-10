package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Mutation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * One kind of bred organism, from data (#54): {@code data/<ns>/exile_genomics/kind/<kind>.json}. A datapack registry
 * synced to clients, so the Breeder's Loupe tooltip reads the same genes the server rolls. Crops are
 * {@code exile_genomics:crop}; bees, trees and livestock join as files of their own.
 *
 * @param genes     the genes, each with its alleles, wild type first
 * @param vigor     hybrid vigor per stat at full heterozygosity ({@link GeneSet})
 * @param landraces allele weights for gene-less seed by where it grows: the first rule is the default, and each later
 *                  rule whose bands match the place replaces the weights of the genes it names
 * @param excludeNamespaces mods whose organisms of this kind carry no genes (resource crops that make ore essence:
 *                  multiplying them would break the finite world)
 * @param mutations species crosses that can make a new species (#1013, {@link CropMutations}); conditions are
 *                  {@code warmth:<band>}, {@code wetness:<band>}, {@code soil:<block id>} and {@code resonance:<level>}
 */
public record GenomeKind(List<Gene> genes, Map<String, Double> vigor, List<LandraceRule> landraces, List<String> excludeNamespaces,
                         List<Mutation> mutations) {
    public static final ResourceKey<Registry<GenomeKind>> REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "kind"));
    public static final ResourceKey<GenomeKind> CROP =
            ResourceKey.create(REGISTRY, ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "crop"));

    /** Allele weights (gene to allele to weight) for places in the listed bands; an empty band list matches any. */
    public record LandraceRule(List<String> warmth, List<String> wetness, Map<String, Map<String, Double>> weights) {
        static final Codec<LandraceRule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("warmth", List.of()).forGetter(LandraceRule::warmth),
                Codec.STRING.listOf().optionalFieldOf("wetness", List.of()).forGetter(LandraceRule::wetness),
                Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.DOUBLE)).fieldOf("weights").forGetter(LandraceRule::weights)
        ).apply(i, LandraceRule::new));

        boolean matches(RoomClimate.Warmth w, RoomClimate.Wetness d) {
            return (warmth.isEmpty() || warmth.contains(w.id())) && (wetness.isEmpty() || wetness.contains(d.id()));
        }
    }

    public static final Codec<GenomeKind> CODEC = RecordCodecBuilder.create(i -> i.group(
            GenomeCodecs.GENE.listOf().fieldOf("genes").forGetter(GenomeKind::genes),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("vigor", Map.of()).forGetter(GenomeKind::vigor),
            LandraceRule.CODEC.listOf().optionalFieldOf("landraces", List.of()).forGetter(GenomeKind::landraces),
            Codec.STRING.listOf().optionalFieldOf("exclude_namespaces", List.of()).forGetter(GenomeKind::excludeNamespaces),
            GenomeCodecs.MUTATION.listOf().optionalFieldOf("mutations", List.of()).forGetter(GenomeKind::mutations)
    ).apply(i, GenomeKind::new));

    public GenomeKind {
        genes = List.copyOf(genes);
        vigor = Map.copyOf(vigor);
        landraces = List.copyOf(landraces);
        excludeNamespaces = List.copyOf(excludeNamespaces);
        mutations = List.copyOf(mutations);
    }

    public GeneSet set() {
        return new GeneSet("genome kind", genes, vigor);
    }

    /** The allele weights for a place: the default rule, overridden gene by gene by each later rule that matches. */
    public Map<String, Map<String, Double>> weightsFor(RoomClimate.Outdoor outdoor) {
        RoomClimate.Warmth w = RoomClimate.Warmth.of(outdoor.tempC());
        RoomClimate.Wetness d = RoomClimate.Wetness.of(outdoor.humidity());
        Map<String, Map<String, Double>> out = new HashMap<>();
        for (int i = 0; i < landraces.size(); i++) {
            LandraceRule r = landraces.get(i);
            if (i == 0 || r.matches(w, d)) out.putAll(r.weights());
        }
        return out;
    }

    /** The kind from the level's registries, if the data defines it. */
    public static Optional<GenomeKind> get(RegistryAccess access, ResourceKey<GenomeKind> key) {
        return access.registry(REGISTRY).flatMap(r -> Optional.ofNullable(r.get(key)));
    }
}
