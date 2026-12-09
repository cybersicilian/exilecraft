package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Item component {@code exile_tinkers:forged} on a Tinkers part made by hand: its quality grade, its temper (forged
 * steels only; {@link Temper#SOFT} until quenched, absent for metals that never take one), who made it, the material
 * (the forging metal row, or the Tinkers material of a whittled or carved part), how it was made ({@link Craft}) and the
 * fold whose trait it carries ({@link Folds}: folded by a smith with the Damascus perk, #302).
 * Assembly ({@code assembly/}) reads it, through {@link ForgedTools}, for the grade of the tool built from it.
 */
public record Forged(ForgeQuality quality, Optional<Temper> temper, String smith, ResourceLocation metal,
                     Craft craft, Optional<ResourceLocation> fold) {
    private static final Codec<Craft> CRAFT = Codec.STRING.xmap(id -> Craft.byId(id).orElse(Craft.FORGED), Craft::id);
    private static final StreamCodec<ByteBuf, Craft> CRAFT_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> Craft.values()[i], Craft::ordinal);

    /** A forged part. */
    public Forged(ForgeQuality quality, Optional<Temper> temper, String smith, ResourceLocation metal) {
        this(quality, temper, smith, metal, Craft.FORGED, Optional.empty());
    }

    /** A whittled or carved part: no temper. */
    public static Forged byHand(ForgeQuality quality, String maker, ResourceLocation material, Craft craft) {
        return new Forged(quality, Optional.empty(), maker, material, craft, Optional.empty());
    }

    /** A grade by its id ({@code "fine"}), for any component that records one. */
    public static final Codec<ForgeQuality> QUALITY = Codec.STRING.xmap(
            id -> ForgeQuality.byId(id).orElse(ForgeQuality.PLAIN), ForgeQuality::id);
    private static final Codec<Temper> TEMPER = Codec.STRING.xmap(
            id -> Temper.byId(id).orElse(Temper.SOFT), Temper::id);
    public static final StreamCodec<ByteBuf, ForgeQuality> QUALITY_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> ForgeQuality.values()[i], ForgeQuality::ordinal);
    private static final StreamCodec<ByteBuf, Temper> TEMPER_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> Temper.values()[i], Temper::ordinal);

    public static final Codec<Forged> CODEC = RecordCodecBuilder.create(i -> i.group(
            QUALITY.fieldOf("quality").forGetter(Forged::quality),
            TEMPER.optionalFieldOf("temper").forGetter(Forged::temper),
            Codec.STRING.optionalFieldOf("smith", "").forGetter(Forged::smith),
            ResourceLocation.CODEC.fieldOf("metal").forGetter(Forged::metal),
            CRAFT.optionalFieldOf("craft", Craft.FORGED).forGetter(Forged::craft),
            ResourceLocation.CODEC.optionalFieldOf("fold").forGetter(Forged::fold)
    ).apply(i, Forged::new));
    public static final StreamCodec<ByteBuf, Forged> STREAM = StreamCodec.composite(
            QUALITY_STREAM, Forged::quality,
            ByteBufCodecs.optional(TEMPER_STREAM), Forged::temper,
            ByteBufCodecs.STRING_UTF8, Forged::smith,
            ResourceLocation.STREAM_CODEC, Forged::metal,
            CRAFT_STREAM, Forged::craft,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Forged::fold,
            Forged::new);

    public Forged withTemper(Temper t) {
        return new Forged(quality, Optional.of(t), smith, metal, craft, fold);
    }

    public Forged withQuality(ForgeQuality q) {
        return new Forged(q, temper, smith, metal, craft, fold);
    }

    public Forged withFold(Optional<ResourceLocation> f) {
        return new Forged(quality, temper, smith, metal, craft, f);
    }
}
