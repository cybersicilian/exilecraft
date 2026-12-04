package com.cybersicilian.exile_commons.resident;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** A stateless specialist definition supplied by a datapack. {@code slim}: the skin is drawn for slim (Alex) arms. */
public record ResidentDefinition(String name, int order, Optional<ResourceLocation> skin, boolean slim, Optional<String> profession,
                                 String room, Optional<ResourceLocation> workBlock, Arrival arrival,
                                 List<Service> service, List<String> goods, Dialogue dialogue,
                                 Optional<Bound> bound) {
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
            Dialogue.CODEC.optionalFieldOf("dialogue", new Dialogue(List.of(), List.of(), List.of())).forGetter(ResidentDefinition::dialogue),
            Bound.CODEC.optionalFieldOf("bound").forGetter(ResidentDefinition::bound)
    ).apply(i, ResidentDefinition::new));

    public record Arrival(String type, List<ResourceLocation> items, Optional<String> flag) {
        public static final Codec<Arrival> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Arrival::type),
                ResourceLocation.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Arrival::items),
                Codec.STRING.optionalFieldOf("flag").forGetter(Arrival::flag)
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
