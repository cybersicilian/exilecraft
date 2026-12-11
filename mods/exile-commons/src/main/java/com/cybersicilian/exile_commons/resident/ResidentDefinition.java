package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.town.Needs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * A stateless specialist definition supplied by a datapack. {@code slim}: they have the slender body (and a woman's name)
 * or the broad one; without it their id decides, as anyone's does. {@code species}: the body they are drawn on (a
 * character species id, as {@code piglin}; human without it). Their face, hair and clothes are the client's
 * ({@code people} in an {@code exile_looks} table, by this definition's id).
 * {@code goods} are town commodities they sell from the town's stock; {@code wares} are their own stock, restocked each
 * day and opened by progression flags, as a Terraria shop grows with each boss. {@code likes} and {@code dislikes} are
 * neighbours and {@code #biome} tags ({@link com.cybersicilian.exile_commons.town.Affinities}).
 */
public record ResidentDefinition(String name, int order, Optional<Boolean> slim, Optional<String> species,
                                 Optional<String> profession, String room, Optional<ResourceLocation> workBlock, Arrival arrival,
                                 List<Service> service, List<String> goods, List<Ware> wares, Dialogue dialogue,
                                 Optional<Bound> bound, Traits traits) {
    private static final Codec<Double> WEIGHT = Codec.doubleRange(0, 10);
    /** {@code "needs": {"safety": 2}}: each need's weight on mood, default 1 (Needs.Weights). */
    public static final Codec<Needs.Weights> NEEDS = RecordCodecBuilder.create(i -> i.group(
            WEIGHT.optionalFieldOf("food", 1.0).forGetter(Needs.Weights::food),
            WEIGHT.optionalFieldOf("home", 1.0).forGetter(Needs.Weights::home),
            WEIGHT.optionalFieldOf("work", 1.0).forGetter(Needs.Weights::work),
            WEIGHT.optionalFieldOf("safety", 1.0).forGetter(Needs.Weights::safety),
            WEIGHT.optionalFieldOf("community", 1.0).forGetter(Needs.Weights::community)
    ).apply(i, Needs.Weights::new));

    /**
     * Who they are, read from the same JSON object as the rest (a map codec, so no nesting): their likes and
     * dislikes, their verb, and how much each need weighs on their mood. A record of its own because one
     * RecordCodecBuilder takes at most 16 fields.
     */
    public record Traits(List<String> likes, List<String> dislikes, Optional<VerbSpec> verb, Needs.Weights needs) {
        public static final MapCodec<Traits> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("likes", List.of()).forGetter(Traits::likes),
                Codec.STRING.listOf().optionalFieldOf("dislikes", List.of()).forGetter(Traits::dislikes),
                VerbSpec.CODEC.optionalFieldOf("verb").forGetter(Traits::verb),
                NEEDS.optionalFieldOf("needs", Needs.Weights.EVEN).forGetter(Traits::needs)
        ).apply(i, Traits::new));
    }

    public List<String> likes() { return traits.likes(); }

    public List<String> dislikes() { return traits.dislikes(); }

    public Optional<VerbSpec> verb() { return traits.verb(); }

    public Needs.Weights needs() { return traits.needs(); }

    public static final Codec<ResidentDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(ResidentDefinition::name),
            Codec.INT.optionalFieldOf("order", 100).forGetter(ResidentDefinition::order),
            Codec.BOOL.optionalFieldOf("slim").forGetter(ResidentDefinition::slim),
            Codec.STRING.optionalFieldOf("species").forGetter(ResidentDefinition::species),
            Codec.STRING.optionalFieldOf("profession").forGetter(ResidentDefinition::profession),
            Codec.STRING.optionalFieldOf("room", "bedroom").forGetter(ResidentDefinition::room),
            ResourceLocation.CODEC.optionalFieldOf("work_block").forGetter(ResidentDefinition::workBlock),
            Arrival.CODEC.fieldOf("arrival").forGetter(ResidentDefinition::arrival),
            Service.CODEC.listOf().optionalFieldOf("service", List.of()).forGetter(ResidentDefinition::service),
            Codec.STRING.listOf().optionalFieldOf("goods", List.of()).forGetter(ResidentDefinition::goods),
            Ware.CODEC.listOf().optionalFieldOf("wares", List.of()).forGetter(ResidentDefinition::wares),
            Dialogue.CODEC.optionalFieldOf("dialogue", new Dialogue(List.of(), List.of(), List.of())).forGetter(ResidentDefinition::dialogue),
            Bound.CODEC.optionalFieldOf("bound").forGetter(ResidentDefinition::bound),
            Traits.MAP_CODEC.forGetter(ResidentDefinition::traits)
    ).apply(i, ResidentDefinition::new));

    /**
     * The one thing a specialist does besides keeping shop ({@link com.cybersicilian.exile_commons.resident.verbs.Verbs}):
     * {@code id} names the verb; the rest is that verb's settings, each read only by the verbs that need it. {@code tag}
     * and {@code exclude} pick items (the Angler's fish), {@code items} name them (the Zoologist's containers),
     * {@code copper} is a base price or payment, {@code per_day} how often a day, {@code rewards} what it gives.
     */
    public record VerbSpec(String id, Optional<String> tag, Optional<String> exclude, List<ResourceLocation> items,
                           long copper, int perDay, List<Ware> rewards) {
        public static final Codec<VerbSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(VerbSpec::id),
                Codec.STRING.optionalFieldOf("tag").forGetter(VerbSpec::tag),
                Codec.STRING.optionalFieldOf("exclude").forGetter(VerbSpec::exclude),
                ResourceLocation.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(VerbSpec::items),
                Codec.LONG.optionalFieldOf("copper", 0L).forGetter(VerbSpec::copper),
                Codec.INT.optionalFieldOf("per_day", 1).forGetter(VerbSpec::perDay),
                Ware.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(VerbSpec::rewards)
        ).apply(i, VerbSpec::new));
    }

    /**
     * One thing a specialist sells from their own stock: {@code count} of {@code item} for {@code copper} (before the
     * price level and their mood), at most {@code per_day} times a day per town, once the flag {@code after} is set
     * and the town's museum prestige ({@code Settlement.prestige()}, species exhibited) has reached {@code prestige}.
     * {@code components} are item components as JSON, read with the world's registries when offered (a
     * dyed item's colour); {@code native} is a {@code #biome} tag where it grows wild, so it isn't sold in a town there;
     * {@code ring} the one globe ring whose towns sell it (the Gemcutter's rough of the home ring, #1512).
     */
    public record Ware(ResourceLocation item, int count, long copper, Optional<String> after, int perDay,
                       Optional<JsonElement> components, Optional<String> nativeTo, int prestige,
                       Optional<String> ring) {
        public static final Codec<Ware> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Ware::item),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Ware::count),
                Codec.LONG.optionalFieldOf("copper", 0L).forGetter(Ware::copper),
                Codec.STRING.optionalFieldOf("after").forGetter(Ware::after),
                Codec.INT.optionalFieldOf("per_day", 4).forGetter(Ware::perDay),
                ExtraCodecs.JSON.optionalFieldOf("components").forGetter(Ware::components),
                Codec.STRING.optionalFieldOf("native").forGetter(Ware::nativeTo),
                Codec.INT.optionalFieldOf("prestige", 0).forGetter(Ware::prestige),
                Codec.STRING.optionalFieldOf("ring").forGetter(Ware::ring)
        ).apply(i, Ware::new));
    }

    /** How they come; {@code with}: specialists who must already live in the town (the Sapper waits for the Peddler). */
    public record Arrival(String type, List<ResourceLocation> items, Optional<String> flag, List<ResourceLocation> with) {
        public static final Codec<Arrival> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Arrival::type),
                ResourceLocation.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Arrival::items),
                Codec.STRING.optionalFieldOf("flag").forGetter(Arrival::flag),
                ResourceLocation.CODEC.listOf().optionalFieldOf("with", List.of()).forGetter(Arrival::with)
        ).apply(i, Arrival::new));
    }

    public record Service(String kind, Optional<String> level, Optional<String> objective,
                          Optional<String> commodity, double amount) {
        public static final Codec<Service> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Service::kind),
                Codec.STRING.optionalFieldOf("level").forGetter(Service::level),
                Codec.STRING.optionalFieldOf("objective").forGetter(Service::objective),
                Codec.STRING.optionalFieldOf("commodity").forGetter(Service::commodity),
                Codec.DOUBLE.optionalFieldOf("amount", 0.0).forGetter(Service::amount)
        ).apply(i, Service::new));
    }

    public record Dialogue(List<String> greet, List<String> refuse, List<String> bound) {
        public static final Codec<Dialogue> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("greet", List.of()).forGetter(Dialogue::greet),
                Codec.STRING.listOf().optionalFieldOf("refuse", List.of()).forGetter(Dialogue::refuse),
                Codec.STRING.listOf().optionalFieldOf("bound", List.of()).forGetter(Dialogue::bound)
        ).apply(i, Dialogue::new));
    }

    public record Bound(ResourceLocation structure, ResourceLocation hook) {
        public static final Codec<Bound> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("structure").forGetter(Bound::structure),
                ResourceLocation.CODEC.fieldOf("hook").forGetter(Bound::hook)
        ).apply(i, Bound::new));
    }
}
