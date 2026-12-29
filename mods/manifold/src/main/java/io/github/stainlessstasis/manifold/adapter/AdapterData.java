package io.github.stainlessstasis.manifold.adapter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * What the factory network saves for adapters (#1144, #1272), under the snapshot's optional {@code adapters} key: each
 * foreign edge's frozen record, each grid interface's stored FE and each container tank's fluid (the network owns the
 * stores, so they outlive the block entities' chunks). Saves from before adapters have no key and load as
 * {@link #EMPTY}; saves from before the fluid edge have no {@code tanks} and no rate {@code kind}, and their rates load
 * as items, or energy for {@link Flow#FE}.
 */
public record AdapterData(List<Edge> edges, List<Energy> energy, List<Tank> tanks) {
    public static final AdapterData EMPTY = new AdapterData(List.of(), List.of(), List.of());

    public record Rate(Flow.Kind kind, ResourceLocation resource, boolean intoEngine, double perTick, double remainder) {
        public Rate(Flow.Kind kind, ResourceLocation resource, boolean intoEngine, double perTick) {
            this(kind, resource, intoEngine, perTick, 0);
        }

        static final Codec<Rate> CODEC = RecordCodecBuilder.create(i -> i.group(
                Flow.Kind.CODEC.optionalFieldOf("kind", Flow.Kind.ITEM).forGetter(Rate::kind),
                ResourceLocation.CODEC.fieldOf("resource").forGetter(Rate::resource),
                Codec.BOOL.fieldOf("intoEngine").forGetter(Rate::intoEngine),
                Codec.DOUBLE.fieldOf("perTick").forGetter(Rate::perTick),
                Codec.DOUBLE.optionalFieldOf("remainder", 0d).forGetter(Rate::remainder)
        ).apply(i, Rate::new));

        public Rate {
            if (Flow.FE.equals(resource)) kind = Flow.Kind.ENERGY; // saved before kinds: FE was told by its id
            if (!kind.matter() || !(remainder >= 0 && remainder < 1)) remainder = 0;
        }

        public Flow flow() {
            return new Flow(kind, resource, intoEngine);
        }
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

    /** A container tank's contents, in mB; only tanks holding fluid are saved. */
    public record Tank(GlobalPos pos, ResourceLocation fluid, int amountMb) {
        static final Codec<Tank> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Tank::pos),
                ResourceLocation.CODEC.fieldOf("fluid").forGetter(Tank::fluid),
                Codec.INT.optionalFieldOf("amountMb", 0).forGetter(Tank::amountMb)
        ).apply(i, Tank::new));
    }

    public static final Codec<AdapterData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Edge.CODEC.listOf().optionalFieldOf("edges", List.of()).forGetter(AdapterData::edges),
            Energy.CODEC.listOf().optionalFieldOf("energy", List.of()).forGetter(AdapterData::energy),
            Tank.CODEC.listOf().optionalFieldOf("tanks", List.of()).forGetter(AdapterData::tanks)
    ).apply(i, AdapterData::new));
}
