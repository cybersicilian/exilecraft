package com.cybersicilian.exile_commons.resident;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A stateless specialist definition supplied by a datapack. {@code slim}: the skin is drawn for slim (Alex) arms.
 * {@code goods} are town commodities they sell from the town's stock; {@code wares} are their own stock, restocked each
 * day and opened by progression flags, as a Terraria shop grows with each boss. {@code likes} and {@code dislikes} are
 * neighbours and {@code #biome} tags ({@link com.cybersicilian.exile_commons.town.Affinities}).
 */
public record ResidentDefinition(String name, int order, Optional<ResourceLocation> skin, boolean slim, Optional<String> profession,
                                 String room, Optional<ResourceLocation> workBlock, Arrival arrival,
                                 List<Service> service, List<String> goods, List<Ware> wares, Dialogue dialogue,
                                 Optional<Bound> bound, List<String> likes, List<String> dislikes) {
    public static final Codec<ResidentDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(ResidentDefinition::name),
            Codec.INT.optionalFieldOf("order", 100).forGetter(ResidentDefinition::order),
            ResourceLocation.CODEC.optionalFieldOf("skin").forGetter(ResidentDefinition::skin),
            Codec.BOOL.optionalFieldOf("slim", false).forGetter(ResidentDefinition::slim),
            Codec.STRING.optionalFieldOf("profession").forGetter(ResidentDefinition::profession),
            Codec.STRING.optionalFieldOf("room", "bedroom").forGetter(ResidentDefinition::room),
            ResourceLocation.CODEC.optionalFieldOf("work_block").forGetter(ResidentDefinition::workBlock),
            Arrival.CODEC.fieldOf("arrival").forGetter(ResidentDefinition::arrival),
            Service.CODEC.listOf().optionalFieldOf("service", List.of()).forGetter(ResidentDefinition::service),
            Codec.STRING.listOf().optionalFieldOf("goods", List.of()).forGetter(ResidentDefinition::goods),
            Ware.CODEC.listOf().optionalFieldOf("wares", List.of()).forGetter(ResidentDefinition::wares),
            Dialogue.CODEC.optionalFieldOf("dialogue", new Dialogue(List.of(), List.of(), List.of())).forGetter(ResidentDefinition::dialogue),
            Bound.CODEC.optionalFieldOf("bound").forGetter(ResidentDefinition::bound),
            Codec.STRING.listOf().optionalFieldOf("likes", List.of()).forGetter(ResidentDefinition::likes),
            Codec.STRING.listOf().optionalFieldOf("dislikes", List.of()).forGetter(ResidentDefinition::dislikes)
    ).apply(i, ResidentDefinition::new));

    /**
     * One thing a specialist sells from their own stock: {@code count} of {@code item} for {@code copper} (before the
     * price level and their mood), at most {@code per_day} times a day per town, once the flag {@code after} is set.
     */
    public record Ware(ResourceLocation item, int count, long copper, Optional<String> after, int perDay) {
        public static final Codec<Ware> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Ware::item),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Ware::count),
                Codec.LONG.fieldOf("copper").forGetter(Ware::copper),
                Codec.STRING.optionalFieldOf("after").forGetter(Ware::after),
                Codec.INT.optionalFieldOf("per_day", 4).forGetter(Ware::perDay)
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
