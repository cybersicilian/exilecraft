package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** {@code exile_tinkers:by_daylight}: one attribute by day, another by night; the value is the amount of each. */
public final class ByDaylightBonus extends HookBonus {
    public static final Codec<ByDaylightBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(),
            BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("day").forGetter(ByDaylightBonus::day),
            BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("night").forGetter(ByDaylightBonus::night),
            AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE)
                    .forGetter(ByDaylightBonus::operation),
            VALUES.forGetter(HookBonus::values)).apply(i, ByDaylightBonus::new));

    private final Holder<Attribute> day;
    private final Holder<Attribute> night;
    private final AttributeModifier.Operation operation;

    public ByDaylightBonus(GemClass gemClass, Holder<Attribute> day, Holder<Attribute> night,
            AttributeModifier.Operation operation, Map<Purity, Float> values) {
        super(gemClass, values);
        this.day = day;
        this.night = night;
        this.operation = operation;
    }

    public Holder<Attribute> day() {
        return day;
    }

    public Holder<Attribute> night() {
        return night;
    }

    public AttributeModifier.Operation operation() {
        return operation;
    }

    @Override
    protected String key() {
        return "by_daylight";
    }

    @Override
    protected Component subject() {
        return Component.translatable(day.value().getDescriptionId()).append(" / ")
                .append(Component.translatable(night.value().getDescriptionId()));
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
