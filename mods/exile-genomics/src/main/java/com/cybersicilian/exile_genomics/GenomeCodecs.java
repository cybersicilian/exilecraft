package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.Allele;
import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.Genome;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Save and network forms of the genome rules (libs/exile-rules genome package), one place for every Genomics file. */
public final class GenomeCodecs {
    private GenomeCodecs() {}

    /** {@code "fair/meagre"}: the pair as one short string, so a saved genome reads like a Punnett square label. */
    public static final Codec<AllelePair> PAIR = Codec.STRING.comapFlatMap(s -> {
        int slash = s.indexOf('/');
        if (slash <= 0 || slash == s.length() - 1) return com.mojang.serialization.DataResult.error(() -> "allele pair must be a/b: " + s);
        return com.mojang.serialization.DataResult.success(AllelePair.of(s.substring(0, slash), s.substring(slash + 1)));
    }, p -> p.first() + "/" + p.second());

    public static final Codec<Genome> GENOME = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("species").forGetter(Genome::species),
            Codec.unboundedMap(Codec.STRING, PAIR).fieldOf("genes").forGetter(Genome::genes),
            Codec.STRING.optionalFieldOf("line").forGetter(Genome::line)
    ).apply(i, Genome::new));

    public static final StreamCodec<ByteBuf, Genome> GENOME_STREAM = ByteBufCodecs.fromCodec(GENOME);

    public static final Codec<Allele> ALLELE = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Allele::id),
            Codec.INT.optionalFieldOf("dominance", 0).forGetter(Allele::dominance),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("stats", Map.of()).forGetter(Allele::stats),
            Codec.STRING.listOf().optionalFieldOf("traits", List.of()).forGetter(a -> List.copyOf(a.traits()))
    ).apply(i, (id, dom, stats, traits) -> new Allele(id, dom, stats, new HashSet<>(traits))));

    public static final Codec<Gene> GENE = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Gene::id),
            ALLELE.listOf().fieldOf("alleles").forGetter(Gene::alleles)
    ).apply(i, Gene::new));
}
