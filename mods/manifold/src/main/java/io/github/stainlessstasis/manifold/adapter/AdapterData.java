package io.github.stainlessstasis.manifold.adapter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * What the factory network saves for adapters (#1144), under the snapshot's optional {@code adapters} key: each foreign
 * edge's frozen record, and each grid interface's stored FE (the network owns the store, so it outlives the block
 * entity's chunk). Saves from before adapters have no key and load as {@link #EMPTY}.
 */
public record AdapterData(List<Edge> edges, List<Energy> energy) {
    public static final AdapterData EMPTY = new AdapterData(List.of(), List.of());

    public record Rate(ResourceLocation resource, boolean intoEngine, double perTick) {
        static final Codec<Rate> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("resource").forGetter(Rate::resource),
                Codec.BOOL.fieldOf("intoEngine").forGetter(Rate::intoEngine),
                Codec.DOUBLE.fieldOf("perTick").forGetter(Rate::perTick)
        ).apply(i, Rate::new));
    }

    public record Edge(GlobalPos pos, List<Rate> rates) {
        static final Codec<Edge> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Edge::pos),
                Rate.CODEC.listOf().optionalFieldOf("rates", List.of()).forGetter(Edge::rates)
        ).apply(i, Edge::new));
    }

    public record Energy(GlobalPos pos, double storedFe) {
        static final Codec<Energy> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Energy::pos),
                Codec.DOUBLE.optionalFieldOf("storedFe", 0d).forGetter(Energy::storedFe)
        ).apply(i, Energy::new));
    }

    public static final Codec<AdapterData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Edge.CODEC.listOf().optionalFieldOf("edges", List.of()).forGetter(AdapterData::edges),
            Energy.CODEC.listOf().optionalFieldOf("energy", List.of()).forGetter(AdapterData::energy)
    ).apply(i, AdapterData::new));
}
